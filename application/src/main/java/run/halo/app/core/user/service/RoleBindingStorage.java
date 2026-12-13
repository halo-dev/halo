package run.halo.app.core.user.service;

import io.r2dbc.spi.Readable;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import run.halo.app.core.extension.RoleBinding;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.storage.FieldMapping;
import run.halo.app.extension.storage.JsonColumns;
import run.halo.app.extension.storage.LabelStorageStrategy;
import run.halo.app.extension.storage.RelationalEntityMapping;
import run.halo.app.extension.storage.RelationalExtensionStorage;
import run.halo.app.extension.storage.RowReadUtils;
import run.halo.app.extension.storage.SqlQueryTranslator;
import tools.jackson.core.type.TypeReference;

/**
 * Relational storage for {@link RoleBinding}.
 *
 * <p>The subject list is stored as JSON on the binding row. {@code subjects} queries use a child table of
 * {@link RoleBinding.Subject#toString()} keys, which is what the in-memory multi-value index stores. Each key is capped
 * at 255 characters.
 */
@Component
public class RoleBindingStorage extends RelationalExtensionStorage<RoleBinding> {

    public static final String TABLE_NAME = "role_bindings";

    public static final String SUBJECTS_TABLE = "role_binding_subjects";

    public RoleBindingStorage(
            DatabaseClient databaseClient,
            ReactiveTransactionManager transactionManager,
            LabelStorageStrategy labelStorage,
            SqlQueryTranslator queryTranslator) {
        super(databaseClient, transactionManager, labelStorage, queryTranslator, new Mapping());
    }

    static final class Mapping implements RelationalEntityMapping<RoleBinding> {

        private static final TypeReference<List<RoleBinding.Subject>> SUBJECTS = new TypeReference<>() {};

        private static final int SUBJECT_KEY_LIMIT = 255;

        private static final String COL_ROLE_KIND = "role_ref_kind";
        private static final String COL_ROLE_NAME = "role_ref_name";
        private static final String COL_ROLE_API_GROUP = "role_ref_api_group";
        private static final String COL_SUBJECTS = "subjects";

        private static final List<ColumnSpec> COLUMNS = List.of(
                new ColumnSpec(COL_ROLE_KIND, String.class),
                new ColumnSpec(COL_ROLE_NAME, String.class),
                new ColumnSpec(COL_ROLE_API_GROUP, String.class),
                new ColumnSpec(COL_SUBJECTS, String.class));

        private static final Map<String, FieldMapping> FIELDS = RelationalEntityMapping.fieldMappings()
                .column("roleRef.name", COL_ROLE_NAME, String.class, true)
                .build();

        private static final List<MultiValueField> MULTI_FIELDS =
                List.of(new MultiValueField("subjects", SUBJECTS_TABLE, "binding_name", "subject_key", String.class));

        @Override
        public Class<RoleBinding> extensionType() {
            return RoleBinding.class;
        }

        @Override
        public String tableName() {
            return TABLE_NAME;
        }

        @Override
        public List<ColumnSpec> entityColumns() {
            return COLUMNS;
        }

        @Override
        public Map<String, FieldMapping> entityFieldMappings() {
            return FIELDS;
        }

        @Override
        public List<MultiValueField> multiValueFields() {
            return MULTI_FIELDS;
        }

        @Override
        public Set<String> multiValue(RoleBinding extension, String fieldName) {
            Assert.isTrue("subjects".equals(fieldName), "Unknown multi-value field: " + fieldName);
            var subjects = extension.getSubjects();
            if (CollectionUtils.isEmpty(subjects)) {
                return Set.of();
            }
            var keys = new LinkedHashSet<String>();
            for (var subject : subjects) {
                if (subject == null) {
                    continue;
                }
                var key = subject.toString();
                if (key.length() > SUBJECT_KEY_LIMIT) {
                    throw new IllegalArgumentException("RoleBinding subject key exceeds " + SUBJECT_KEY_LIMIT
                            + " characters: " + extension.getMetadata().getName());
                }
                keys.add(key);
            }
            return keys;
        }

        @Override
        public Map<String, @Nullable Object> extractEntityColumns(RoleBinding binding) {
            var roleRef = binding.getRoleRef();
            var values = new LinkedHashMap<String, @Nullable Object>(COLUMNS.size());
            values.put(COL_ROLE_KIND, roleRef == null ? null : roleRef.getKind());
            values.put(COL_ROLE_NAME, roleRef == null ? null : roleRef.getName());
            values.put(COL_ROLE_API_GROUP, roleRef == null ? null : roleRef.getApiGroup());
            values.put(COL_SUBJECTS, JsonColumns.write(binding.getSubjects()));
            return values;
        }

        @Override
        public RoleBinding mapRow(Readable row, Metadata metadata) {
            var binding = new RoleBinding();
            binding.setMetadata(metadata);
            var roleName = RowReadUtils.readString(row, COL_ROLE_NAME);
            var roleKind = RowReadUtils.readString(row, COL_ROLE_KIND);
            var roleApiGroup = RowReadUtils.readString(row, COL_ROLE_API_GROUP);
            if (roleName != null || roleKind != null || roleApiGroup != null) {
                var roleRef = new RoleBinding.RoleRef();
                roleRef.setName(roleName);
                roleRef.setKind(roleKind);
                roleRef.setApiGroup(roleApiGroup);
                binding.setRoleRef(roleRef);
            }
            binding.setSubjects(JsonColumns.read(RowReadUtils.readString(row, COL_SUBJECTS), SUBJECTS));
            return binding;
        }
    }
}
