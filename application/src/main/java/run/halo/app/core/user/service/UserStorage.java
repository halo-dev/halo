package run.halo.app.core.user.service;

import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import run.halo.app.core.extension.User;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.storage.FieldMapping;
import run.halo.app.extension.storage.LabelStorageStrategy;
import run.halo.app.extension.storage.RelationalEntityMapping;
import run.halo.app.extension.storage.RelationalExtensionStorage;
import run.halo.app.extension.storage.RowReadUtils;
import run.halo.app.extension.storage.SqlQueryTranslator;
import run.halo.app.infra.utils.JacksonUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Relational storage for {@link User}.
 *
 * <p>{@code spec.email} is queried with {@code LOWER(email)} against the raw query key, because the in-memory index
 * lowercases the stored address and leaves the query key unchanged. {@code spec.disabled} treats SQL NULL as false.
 * {@code roles} is a child table projected from the {@code rbac.authorization.halo.run/role-names} annotation.
 */
@Component
public class UserStorage extends RelationalExtensionStorage<User> {

    public static final String TABLE_NAME = "users";

    public static final String ROLES_TABLE = "user_roles";

    public UserStorage(
            DatabaseClient databaseClient,
            ReactiveTransactionManager transactionManager,
            LabelStorageStrategy labelStorage,
            SqlQueryTranslator queryTranslator) {
        super(databaseClient, transactionManager, labelStorage, queryTranslator, new Mapping());
    }

    @Override
    public boolean isOnlyStatusChanged(User oldUser, User newUser) {
        return !Objects.equals(oldUser.getStatus(), newUser.getStatus())
                && Objects.equals(oldUser.getSpec(), newUser.getSpec())
                && metadataEqualIncludingVersion(oldUser.getMetadata(), newUser.getMetadata());
    }

    static final class Mapping implements RelationalEntityMapping<User> {

        private static final JsonMapper JSON_MAPPER = JacksonUtils.MAPPER;

        private static final TypeReference<Set<String>> STRING_SET = new TypeReference<>() {};

        private static final int ROLE_NAME_LIMIT = 255;

        private static final String COL_DISPLAY_NAME = "display_name";
        private static final String COL_AVATAR = "avatar";
        private static final String COL_EMAIL = "email";
        private static final String COL_EMAIL_VERIFIED = "email_verified";
        private static final String COL_PHONE = "phone";
        private static final String COL_ENCODED_PASSWORD = "encoded_password";
        private static final String COL_BIO = "bio";
        private static final String COL_REGISTERED_AT = "registered_at";
        private static final String COL_TWO_FACTOR = "two_factor_auth_enabled";
        private static final String COL_TOTP_SECRET = "totp_encrypted_secret";
        private static final String COL_DISABLED = "disabled";
        private static final String COL_LOGIN_HISTORY_LIMIT = "login_history_limit";
        private static final String COL_PERMALINK = "permalink";

        private static final List<ColumnSpec> COLUMNS = List.of(
                new ColumnSpec(COL_DISPLAY_NAME, String.class),
                new ColumnSpec(COL_AVATAR, String.class),
                new ColumnSpec(COL_EMAIL, String.class),
                new ColumnSpec(COL_EMAIL_VERIFIED, Boolean.class),
                new ColumnSpec(COL_PHONE, String.class),
                new ColumnSpec(COL_ENCODED_PASSWORD, String.class),
                new ColumnSpec(COL_BIO, String.class),
                new ColumnSpec(COL_REGISTERED_AT, Instant.class),
                new ColumnSpec(COL_TWO_FACTOR, Boolean.class),
                new ColumnSpec(COL_TOTP_SECRET, String.class),
                new ColumnSpec(COL_DISABLED, Boolean.class),
                new ColumnSpec(COL_LOGIN_HISTORY_LIMIT, Integer.class),
                new ColumnSpec(COL_PERMALINK, String.class));

        private static final Map<String, FieldMapping> FIELDS = RelationalEntityMapping.fieldMappings()
                .column("spec.displayName", COL_DISPLAY_NAME, String.class, true)
                .lowercaseColumn("spec.email", COL_EMAIL, true)
                .column("spec.emailVerified", COL_EMAIL_VERIFIED, Boolean.class, false)
                .falseIfNullColumn("spec.disabled", COL_DISABLED)
                .build();

        private static final List<MultiValueField> MULTI_FIELDS = List.of(new MultiValueField(
                User.USER_RELATED_ROLES_INDEX, ROLES_TABLE, "user_name", "role_name", String.class));

        @Override
        public Class<User> extensionType() {
            return User.class;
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
        public Set<String> multiValue(User extension, String fieldName) {
            Assert.isTrue(User.USER_RELATED_ROLES_INDEX.equals(fieldName), "Unknown multi-value field: " + fieldName);
            var roles = roleNames(extension);
            for (var role : roles) {
                if (role.length() > ROLE_NAME_LIMIT) {
                    throw new IllegalArgumentException("User role name exceeds " + ROLE_NAME_LIMIT + " characters: "
                            + extension.getMetadata().getName());
                }
            }
            return roles;
        }

        @Override
        public Map<String, @Nullable Object> extractEntityColumns(User user) {
            var spec = user.getSpec();
            var values = new LinkedHashMap<String, @Nullable Object>(COLUMNS.size());
            values.put(COL_DISPLAY_NAME, spec == null ? null : spec.getDisplayName());
            values.put(COL_AVATAR, spec == null ? null : spec.getAvatar());
            values.put(COL_EMAIL, spec == null ? null : spec.getEmail());
            values.put(COL_EMAIL_VERIFIED, spec != null && spec.isEmailVerified());
            values.put(COL_PHONE, spec == null ? null : spec.getPhone());
            values.put(COL_ENCODED_PASSWORD, spec == null ? null : spec.getPassword());
            values.put(COL_BIO, spec == null ? null : spec.getBio());
            values.put(COL_REGISTERED_AT, spec == null ? null : spec.getRegisteredAt());
            values.put(COL_TWO_FACTOR, spec == null ? null : spec.getTwoFactorAuthEnabled());
            values.put(COL_TOTP_SECRET, spec == null ? null : spec.getTotpEncryptedSecret());
            values.put(COL_DISABLED, spec == null ? null : spec.getDisabled());
            values.put(COL_LOGIN_HISTORY_LIMIT, spec == null ? null : spec.getLoginHistoryLimit());
            var status = user.getStatus();
            values.put(COL_PERMALINK, status == null ? null : status.getPermalink());
            return values;
        }

        @Override
        public User mapRow(Readable row, Metadata metadata) {
            var user = new User();
            user.setMetadata(metadata);
            var spec = new User.UserSpec();
            spec.setDisplayName(RowReadUtils.readString(row, COL_DISPLAY_NAME));
            spec.setAvatar(RowReadUtils.readString(row, COL_AVATAR));
            spec.setEmail(RowReadUtils.readString(row, COL_EMAIL));
            spec.setEmailVerified(Boolean.TRUE.equals(RowReadUtils.readBoolean(row, COL_EMAIL_VERIFIED)));
            spec.setPhone(RowReadUtils.readString(row, COL_PHONE));
            spec.setPassword(RowReadUtils.readString(row, COL_ENCODED_PASSWORD));
            spec.setBio(RowReadUtils.readString(row, COL_BIO));
            spec.setRegisteredAt(RowReadUtils.readInstant(row, COL_REGISTERED_AT));
            spec.setTwoFactorAuthEnabled(RowReadUtils.readBoolean(row, COL_TWO_FACTOR));
            spec.setTotpEncryptedSecret(RowReadUtils.readString(row, COL_TOTP_SECRET));
            spec.setDisabled(RowReadUtils.readBoolean(row, COL_DISABLED));
            spec.setLoginHistoryLimit(RowReadUtils.readInteger(row, COL_LOGIN_HISTORY_LIMIT));
            user.setSpec(spec);
            var status = new User.UserStatus();
            status.setPermalink(RowReadUtils.readString(row, COL_PERMALINK));
            user.setStatus(status);
            return user;
        }

        private static Set<String> roleNames(User user) {
            var metadata = user.getMetadata();
            if (metadata == null || CollectionUtils.isEmpty(metadata.getAnnotations())) {
                return Set.of();
            }
            var rolesJson = metadata.getAnnotations().get(User.ROLE_NAMES_ANNO);
            if (!StringUtils.hasText(rolesJson)) {
                return Set.of();
            }
            Set<String> roles = JSON_MAPPER.readValue(rolesJson, STRING_SET);
            if (CollectionUtils.isEmpty(roles)) {
                return Set.of();
            }
            var present = new LinkedHashSet<String>();
            for (var role : roles) {
                if (StringUtils.hasText(role)) {
                    present.add(role);
                }
            }
            return present;
        }
    }
}
