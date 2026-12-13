package run.halo.app.security.device;

import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import run.halo.app.core.extension.Device;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.storage.FieldMapping;
import run.halo.app.extension.storage.LabelStorageStrategy;
import run.halo.app.extension.storage.RelationalEntityMapping;
import run.halo.app.extension.storage.RelationalExtensionStorage;
import run.halo.app.extension.storage.RowReadUtils;
import run.halo.app.extension.storage.SqlQueryTranslator;

/** Relational storage for {@link Device}, queried by {@code spec.principalName}. */
@Component
public class DeviceStorage extends RelationalExtensionStorage<Device> {

    public static final String TABLE_NAME = "devices";

    public DeviceStorage(
            DatabaseClient databaseClient,
            ReactiveTransactionManager transactionManager,
            LabelStorageStrategy labelStorage,
            SqlQueryTranslator queryTranslator) {
        super(databaseClient, transactionManager, labelStorage, queryTranslator, new Mapping());
    }

    @Override
    public boolean isOnlyStatusChanged(Device oldDevice, Device newDevice) {
        return !Objects.equals(oldDevice.getStatus(), newDevice.getStatus())
                && Objects.equals(oldDevice.getSpec(), newDevice.getSpec())
                && metadataEqualIncludingVersion(oldDevice.getMetadata(), newDevice.getMetadata());
    }

    static final class Mapping implements RelationalEntityMapping<Device> {

        private static final String COL_SESSION_ID = "session_id";
        private static final String COL_PRINCIPAL_NAME = "principal_name";
        private static final String COL_IP_ADDRESS = "ip_address";
        private static final String COL_USER_AGENT = "user_agent";
        private static final String COL_REMEMBER_ME_SERIES = "remember_me_series_id";
        private static final String COL_LAST_ACCESSED = "last_accessed_time";
        private static final String COL_LAST_AUTHENTICATED = "last_authenticated_time";
        private static final String COL_BROWSER = "browser";
        private static final String COL_OS = "os";

        private static final List<ColumnSpec> COLUMNS = List.of(
                new ColumnSpec(COL_SESSION_ID, String.class),
                new ColumnSpec(COL_PRINCIPAL_NAME, String.class),
                new ColumnSpec(COL_IP_ADDRESS, String.class),
                new ColumnSpec(COL_USER_AGENT, String.class),
                new ColumnSpec(COL_REMEMBER_ME_SERIES, String.class),
                new ColumnSpec(COL_LAST_ACCESSED, Instant.class),
                new ColumnSpec(COL_LAST_AUTHENTICATED, Instant.class),
                new ColumnSpec(COL_BROWSER, String.class),
                new ColumnSpec(COL_OS, String.class));

        private static final Map<String, FieldMapping> FIELDS = RelationalEntityMapping.fieldMappings()
                .column("spec.principalName", COL_PRINCIPAL_NAME, String.class, true)
                .build();

        @Override
        public Class<Device> extensionType() {
            return Device.class;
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
        public Map<String, @Nullable Object> extractEntityColumns(Device device) {
            var spec = device.getSpec();
            var status = device.getStatus();
            var values = new LinkedHashMap<String, @Nullable Object>(COLUMNS.size());
            values.put(COL_SESSION_ID, spec == null ? null : spec.getSessionId());
            values.put(COL_PRINCIPAL_NAME, spec == null ? null : spec.getPrincipalName());
            values.put(COL_IP_ADDRESS, spec == null ? null : spec.getIpAddress());
            values.put(COL_USER_AGENT, spec == null ? null : spec.getUserAgent());
            values.put(COL_REMEMBER_ME_SERIES, spec == null ? null : spec.getRememberMeSeriesId());
            values.put(COL_LAST_ACCESSED, spec == null ? null : spec.getLastAccessedTime());
            values.put(COL_LAST_AUTHENTICATED, spec == null ? null : spec.getLastAuthenticatedTime());
            values.put(COL_BROWSER, status == null ? null : status.getBrowser());
            values.put(COL_OS, status == null ? null : status.getOs());
            return values;
        }

        @Override
        public Device mapRow(Readable row, Metadata metadata) {
            var device = new Device();
            device.setMetadata(metadata);
            var spec = new Device.Spec();
            spec.setSessionId(RowReadUtils.readString(row, COL_SESSION_ID));
            spec.setPrincipalName(RowReadUtils.readString(row, COL_PRINCIPAL_NAME));
            spec.setIpAddress(RowReadUtils.readString(row, COL_IP_ADDRESS));
            spec.setUserAgent(RowReadUtils.readString(row, COL_USER_AGENT));
            spec.setRememberMeSeriesId(RowReadUtils.readString(row, COL_REMEMBER_ME_SERIES));
            spec.setLastAccessedTime(RowReadUtils.readInstant(row, COL_LAST_ACCESSED));
            spec.setLastAuthenticatedTime(RowReadUtils.readInstant(row, COL_LAST_AUTHENTICATED));
            device.setSpec(spec);
            var status = new Device.Status();
            status.setBrowser(RowReadUtils.readString(row, COL_BROWSER));
            status.setOs(RowReadUtils.readString(row, COL_OS));
            device.setStatus(status);
            return device;
        }
    }
}
