package run.halo.app.extension.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.data.domain.Sort;
import org.springframework.r2dbc.core.DatabaseClient;
import run.halo.app.core.extension.RoleBinding;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.PageRequestImpl;
import run.halo.app.extension.index.query.Queries;

/**
 * Unit tests for {@link SqlQueryTranslator} verifying column predicates, label predicates, LIKE escaping, NULLS FIRST
 * sorting, and pagination SQL generation.
 */
class SqlQueryTranslatorTest {

    private SqlQueryTranslator translator;

    private RelationalEntityMapping<RoleBinding> multiValueMapping;

    @BeforeEach
    void setUp() {
        var labelStorage = new SharedTableLabelStorage(mock(DatabaseClient.class));
        translator = new SqlQueryTranslator(labelStorage, DefaultConversionService.getSharedInstance());
        multiValueMapping = new RelationalEntityMapping<>() {
            @Override
            public Class<RoleBinding> extensionType() {
                return RoleBinding.class;
            }

            @Override
            public String tableName() {
                return "role_bindings";
            }

            @Override
            public List<ColumnSpec> entityColumns() {
                return List.of(new ColumnSpec("role_ref_name", String.class));
            }

            @Override
            public Map<String, FieldMapping> entityFieldMappings() {
                return RelationalEntityMapping.fieldMappings()
                        .column("roleRef.name", "role_ref_name", String.class, true)
                        .build();
            }

            @Override
            public Map<String, Object> extractEntityColumns(RoleBinding extension) {
                return Map.of();
            }

            @Override
            public RoleBinding mapRow(Readable row, Metadata metadata) {
                return new RoleBinding();
            }
        };
    }

    @Test
    void shouldTranslateColumnLabelSortAndPage() {
        var options = ListOptions.builder()
                .andQuery(Queries.equal("roleRef.name", "guest"))
                .labelSelector()
                .eq("env", "prod")
                .notExists("hidden")
                .end()
                .build();

        var query = translator.buildSelectPage(
                multiValueMapping, options, PageRequestImpl.of(2, 10, Sort.by(Sort.Order.desc("roleRef.name"))), false);

        assertThat(query.sql())
                .contains("FROM role_bindings t WHERE")
                .contains("t.role_ref_name = ")
                .contains("EXISTS (SELECT 1 FROM extension_labels l WHERE l.resource_type = ")
                .contains("AND l.resource_name = t.name AND l.label_key = ")
                .contains("NOT EXISTS (SELECT 1 FROM extension_labels l WHERE l.resource_type = ")
                .contains(
                        "ORDER BY (CASE WHEN t.role_ref_name IS NULL THEN 0 ELSE 1 END) DESC, t.role_ref_name DESC, t.name ASC")
                .contains("LIMIT ")
                .contains("OFFSET ");

        assertThat(query.bindings().asMap().values()).contains("guest", "env", "prod", "hidden", 10, 10L);
    }

    @Test
    void shouldEscapeLikeWildcardsForStringMatchers() {
        var options = ListOptions.builder()
                .andQuery(Queries.contains("roleRef.name", "100%_test\\x"))
                .build();

        var query = translator.buildSelectNames(multiValueMapping, options, Sort.unsorted(), null, null);
        assertThat(query.sql()).contains("LOWER(t.role_ref_name) LIKE :p0 ESCAPE '\\'");
        assertThat(query.bindings().asMap()).containsEntry("p0", "%100\\%\\_test\\\\x%");
    }

    @Test
    void shouldTranslateInstantTypeConversionViaConversionService() {
        var ts = Instant.parse("2026-05-01T00:00:00Z");
        var options = ListOptions.builder()
                .andQuery(Queries.greaterThan("metadata.creationTimestamp", ts.toString(), false))
                .build();

        var query = translator.buildCount(multiValueMapping, options);
        assertThat(query.sql()).isEqualTo("SELECT COUNT(*) FROM role_bindings t WHERE t.creation_timestamp > :p0");
        assertThat(query.bindings().asMap()).containsEntry("p0", ts);
    }

    @Test
    void shouldCompareLowercasedStoredEmailAndTreatNullDisabledAsFalse() {
        var options = ListOptions.builder()
                .andQuery(Queries.equal("spec.email", "Alice@Example.com"))
                .andQuery(Queries.equal("spec.disabled", false))
                .build();

        var query = translator.buildSelectNames(userMapping(), options, Sort.unsorted(), null, null);

        assertThat(query.sql())
                .contains("LOWER(t.email) = :p0")
                .contains("(CASE WHEN t.disabled IS NULL THEN FALSE ELSE t.disabled END) = :p1");
        assertThat(query.bindings().asMap())
                .containsEntry("p0", "Alice@Example.com")
                .containsEntry("p1", false);
    }

    @Test
    void shouldKeepNullCheckOnRawColumnAndAvoidDoubleLower() {
        var nullQuery = translator.buildSelectNames(
                userMapping(),
                ListOptions.builder().andQuery(Queries.isNull("spec.email")).build(),
                Sort.unsorted(),
                null,
                null);
        assertThat(nullQuery.sql()).contains("WHERE t.email IS NULL").doesNotContain("LOWER(t.email) IS NULL");

        var containsQuery = translator.buildSelectNames(
                userMapping(),
                ListOptions.builder()
                        .andQuery(Queries.contains("spec.email", "Alice"))
                        .build(),
                Sort.unsorted(),
                null,
                null);
        assertThat(containsQuery.sql())
                .contains("LOWER(t.email) LIKE :p0 ESCAPE '\\'")
                .doesNotContain("LOWER(LOWER(");
    }

    @Test
    void shouldQueryMultiValueRolesWithExists() {
        var options = ListOptions.builder()
                .andQuery(Queries.in("roles", List.of("guest", "author")))
                .andQuery(Queries.notEqual("roles", "guest"))
                .build();

        var query = translator.buildSelectNames(userMapping(), options, Sort.by(Sort.Order.asc("roles")), null, null);

        assertThat(query.sql())
                .contains(
                        "EXISTS (SELECT 1 FROM user_roles mv WHERE mv.user_name = t.name AND mv.role_name IN (:p0, :p1))")
                .contains("EXISTS (SELECT 1 FROM user_roles mv WHERE mv.user_name = t.name) AND NOT "
                        + "EXISTS (SELECT 1 FROM user_roles mv WHERE mv.user_name = t.name AND mv.role_name = :p2)")
                .contains("(SELECT MIN(mv.role_name) FROM user_roles mv WHERE mv.user_name = t.name)");
        assertThat(query.bindings().asMap().values()).contains("guest", "author");
    }

    private RelationalEntityMapping<run.halo.app.core.extension.User> userMapping() {
        return new RelationalEntityMapping<>() {
            @Override
            public Class<run.halo.app.core.extension.User> extensionType() {
                return run.halo.app.core.extension.User.class;
            }

            @Override
            public String tableName() {
                return "users";
            }

            @Override
            public List<ColumnSpec> entityColumns() {
                return List.of(new ColumnSpec("email", String.class), new ColumnSpec("disabled", Boolean.class));
            }

            @Override
            public Map<String, FieldMapping> entityFieldMappings() {
                return RelationalEntityMapping.fieldMappings()
                        .lowercaseColumn("spec.email", "email", true)
                        .falseIfNullColumn("spec.disabled", "disabled")
                        .build();
            }

            @Override
            public List<MultiValueField> multiValueFields() {
                return List.of(new MultiValueField("roles", "user_roles", "user_name", "role_name", String.class));
            }

            @Override
            public Map<String, Object> extractEntityColumns(run.halo.app.core.extension.User extension) {
                return Map.of();
            }

            @Override
            public run.halo.app.core.extension.User mapRow(Readable row, Metadata metadata) {
                return new run.halo.app.core.extension.User();
            }
        };
    }
}
