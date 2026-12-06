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
 * Unit tests for {@link SqlQueryTranslator} verifying multi-value child table subqueries, computed predicates, label
 * predicates, LIKE escaping, NULLS FIRST sorting, and pagination SQL generation.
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
                        .multiValue("subjects", "role_binding_subjects", "binding_name", "subject_key", String.class)
                        .computed(
                                "requireSyncOnStartup",
                                (alias, condition, bindings) -> "(" + alias + ".observed_version IS NULL OR " + alias
                                        + ".observed_version < " + alias + ".version)")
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
    void shouldTranslateMultiValueAndLabelAndComputedConditionsToExistsSubqueries() {
        var options = ListOptions.builder()
                .andQuery(Queries.in("subjects", List.of("User/alice", "User/bob")))
                .andQuery(Queries.equal("requireSyncOnStartup", true))
                .labelSelector()
                .eq("env", "prod")
                .notExists("hidden")
                .end()
                .build();

        var query = translator.buildSelectPage(
                multiValueMapping, options, PageRequestImpl.of(2, 10, Sort.by(Sort.Order.desc("roleRef.name"))), false);

        assertThat(query.sql())
                .contains("FROM role_bindings t WHERE")
                .contains(
                        "EXISTS (SELECT 1 FROM role_binding_subjects mv WHERE mv.binding_name = t.name AND mv.subject_key IN (")
                .contains("(t.observed_version IS NULL OR t.observed_version < t.version)")
                .contains("EXISTS (SELECT 1 FROM extension_labels l WHERE l.resource_type = ")
                .contains("AND l.resource_name = t.name AND l.label_key = ")
                .contains("NOT EXISTS (SELECT 1 FROM extension_labels l WHERE l.resource_type = ")
                .contains(
                        "ORDER BY (CASE WHEN t.role_ref_name IS NULL THEN 0 ELSE 1 END) DESC, t.role_ref_name DESC, t.name ASC")
                .contains("LIMIT ")
                .contains("OFFSET ");

        assertThat(query.bindings().asMap().values())
                .contains("User/alice", "User/bob", "env", "prod", "hidden", 10, 10L);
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
}
