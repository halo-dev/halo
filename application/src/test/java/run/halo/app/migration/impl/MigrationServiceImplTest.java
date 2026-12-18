package run.halo.app.migration.impl;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.r2dbc.core.ReactiveSelectOperation.ReactiveSelect;
import org.springframework.data.r2dbc.core.ReactiveSelectOperation.SelectWithQuery;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.transaction.ReactiveTransaction;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.store.ExtensionStore;
import run.halo.app.extension.store.ExtensionStoreRepository;
import run.halo.app.infra.BackupRootGetter;
import run.halo.app.infra.exception.BackupMalformedException;
import run.halo.app.infra.exception.BackupPasswordRequiredException;
import run.halo.app.infra.exception.NotFoundException;
import run.halo.app.infra.properties.HaloProperties;
import run.halo.app.infra.utils.FileUtils;
import run.halo.app.migration.Backup;
import tools.jackson.core.type.TypeReference;

@ExtendWith(MockitoExtension.class)
class MigrationServiceImplTest {

    @Mock
    ExtensionStoreRepository repository;

    @org.mockito.Spy
    run.halo.app.extension.index.IndexSnapshotWriteBarrier snapshotWrites =
            new run.halo.app.extension.index.IndexSnapshotWriteBarrier();

    @Mock
    HaloProperties haloProperties;

    @Mock
    BackupRootGetter backupRoot;

    @Mock
    R2dbcEntityTemplate entityTemplate;

    @Mock
    R2dbcTransactionManager txManager;

    @InjectMocks
    @Spy
    MigrationServiceImpl migrationService;

    @Mock
    ReactiveSelect<ExtensionStore> reactiveSelect;

    @Mock
    SelectWithQuery<ExtensionStore> selectWithQuery;

    @TempDir
    Path tempDir;

    @Test
    void backupTest() throws IOException {
        Files.writeString(tempDir.resolve("fake-file"), "halo", StandardOpenOption.CREATE_NEW);
        var extensionStores = List.of(createExtensionStore("fake-extension-store", "fake-data"));
        var tx = mock(ReactiveTransaction.class);
        when(txManager.getReactiveTransaction(any())).thenReturn(Mono.just(tx));
        when(txManager.commit(tx)).thenReturn(Mono.empty());

        when(entityTemplate.select(ExtensionStore.class)).thenReturn(reactiveSelect);
        when(reactiveSelect.withFetchSize(100)).thenReturn(selectWithQuery);
        when(selectWithQuery.all())
                .thenReturn(Flux.fromIterable(extensionStores))
                .thenReturn(Flux.empty());

        when(haloProperties.getWorkDir()).thenReturn(tempDir);
        when(backupRoot.get()).thenReturn(tempDir.resolve("backups"));
        var startTimestamp = Instant.now();
        var backup = createRunningBackup("fake-backup", startTimestamp);
        StepVerifier.create(migrationService.backup(backup)).verifyComplete();

        // 1. backup workdir
        // 2. package backup
        verify(haloProperties).getWorkDir();
        verify(backupRoot).get();

        var status = backup.getStatus();
        var datetimePart = migrationService.getDateTimeFormatter().format(startTimestamp);
        assertEquals(datetimePart + "-fake-backup.zip", status.getFilename());
        var backupFile = migrationService.getBackupsRoot().resolve(status.getFilename());
        assertTrue(Files.exists(backupFile));
        assertEquals(Files.size(backupFile), status.getSize());

        var target = tempDir.resolve("target");
        try (var zis = new ZipInputStream(Files.newInputStream(backupFile, StandardOpenOption.READ))) {
            FileUtils.unzip(zis, tempDir.resolve("target"));
        }

        var extensionsFile = target.resolve("extensions.data");
        var workdir = target.resolve("workdir");
        assertTrue(Files.exists(extensionsFile));
        assertTrue(Files.exists(workdir));

        var objectMapper = migrationService.getObjectMapper();
        var gotExtensionStores =
                objectMapper.readValue(extensionsFile.toFile(), new TypeReference<List<ExtensionStore>>() {});
        assertEquals(gotExtensionStores, extensionStores);
        assertEquals("halo", Files.readString(workdir.resolve("fake-file")));
    }

    @Test
    void restoreTest() throws IOException, URISyntaxException {
        var unpackedBackup = getClass().getClassLoader().getResource("backups/backup-for-restoration");
        assertNotNull(unpackedBackup);
        var backupFile = tempDir.resolve("backups").resolve("fake-backup.zip");
        Files.createDirectories(backupFile.getParent());
        FileUtils.zip(Path.of(unpackedBackup.toURI()), backupFile);
        var workdir = tempDir.resolve("workdir-for-restoration");
        Files.createDirectory(workdir);

        var expectStore = createExtensionStore("fake-extension-store", "fake-data");
        expectStore.setVersion(null);

        when(haloProperties.getWorkDir()).thenReturn(workdir);
        when(repository.deleteAll()).thenReturn(Mono.empty());
        when(repository.saveAll(List.of(expectStore))).thenReturn(Flux.empty());

        var tx = mock(ReactiveTransaction.class);
        when(txManager.getReactiveTransaction(any())).thenReturn(Mono.just(tx));
        when(txManager.commit(tx)).thenReturn(Mono.empty());

        var content = DataBufferUtils.read(
                backupFile, DefaultDataBufferFactory.sharedInstance, 2048, StandardOpenOption.READ);
        StepVerifier.create(migrationService.restore(content, null)).verifyComplete();
        assertFalse(snapshotWrites.isReusable(), "Restored database must invalidate shutdown snapshots");

        verify(haloProperties).getWorkDir();
        verify(repository).deleteAll();
        verify(repository).saveAll(List.of(expectStore));

        // make sure the workdir is recovered.
        var fakeFile = workdir.resolve("fake-file");
        assertEquals("halo", Files.readString(fakeFile));
    }

    @Test
    void restoreWithMalformedZipFileTest() throws IOException {
        var malformedZip = tempDir.resolve("malformed.zip");
        // Create a zip-like file that triggers ZipException during parsing
        byte[] malformedData = {
            (byte) 0x50,
            (byte) 0x4B,
            (byte) 0x03,
            (byte) 0x04,
            0x14,
            0x00,
            0x08,
            0x00, // data descriptor flag set
            0x00,
            0x00, // stored (not DEFLATED)
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x04,
            0x00,
            0x00,
            0x00,
            0x74,
            0x65,
            0x73,
            0x74
        };
        Files.write(malformedZip, malformedData, StandardOpenOption.CREATE_NEW);

        var content = DataBufferUtils.read(
                malformedZip, DefaultDataBufferFactory.sharedInstance, 2048, StandardOpenOption.READ);
        StepVerifier.create(migrationService.restore(content, null))
                .expectErrorSatisfies(e -> {
                    assertInstanceOf(BackupMalformedException.class, e);
                    var ex = (BackupMalformedException) e;
                    assertEquals("problemDetail.migration.backup.malformed", ex.getDetailMessageCode());
                })
                .verify();
    }

    @Test
    void restoreWithMissingExtensionsDataTest() throws IOException {
        var backupRoot = tempDir.resolve("empty-backup");
        Files.createDirectory(backupRoot);
        var workdir = tempDir.resolve("workdir-for-restoration");
        Files.createDirectory(workdir);

        var backupFile = tempDir.resolve("empty-backup.zip");
        FileUtils.zip(backupRoot, backupFile);

        when(repository.deleteAll()).thenReturn(Mono.empty());

        var tx = mock(ReactiveTransaction.class);
        when(txManager.getReactiveTransaction(any())).thenReturn(Mono.just(tx));
        when(txManager.rollback(tx)).thenReturn(Mono.empty());

        var content = DataBufferUtils.read(
                backupFile, DefaultDataBufferFactory.sharedInstance, 2048, StandardOpenOption.READ);
        StepVerifier.create(migrationService.restore(content, null))
                .expectErrorSatisfies(e -> {
                    assertInstanceOf(BackupMalformedException.class, e);
                    var ex = (BackupMalformedException) e;
                    assertEquals("problemDetail.migration.backup.extensionsNotFound", ex.getDetailMessageCode());
                })
                .verify();
    }

    @Test
    void backupWithPasswordTest() throws IOException {
        Files.writeString(tempDir.resolve("fake-file"), "halo", StandardOpenOption.CREATE_NEW);
        var extensionStores = List.of(createExtensionStore("fake-extension-store", "fake-data"));
        var tx = mock(ReactiveTransaction.class);
        when(txManager.getReactiveTransaction(any())).thenReturn(Mono.just(tx));
        when(txManager.commit(tx)).thenReturn(Mono.empty());

        when(entityTemplate.select(ExtensionStore.class)).thenReturn(reactiveSelect);
        when(reactiveSelect.withFetchSize(100)).thenReturn(selectWithQuery);
        when(selectWithQuery.all())
                .thenReturn(Flux.fromIterable(extensionStores))
                .thenReturn(Flux.empty());

        when(haloProperties.getWorkDir()).thenReturn(tempDir);
        when(backupRoot.get()).thenReturn(tempDir.resolve("backups"));
        var startTimestamp = Instant.now();
        var backup = createRunningBackup("fake-backup", startTimestamp);
        backup.getMetadata().setAnnotations(new HashMap<>(Map.of(Backup.PASSWORD_ANNOTATION, "secret")));

        StepVerifier.create(migrationService.backup(backup)).verifyComplete();

        var status = backup.getStatus();
        var datetimePart = migrationService.getDateTimeFormatter().format(startTimestamp);
        assertEquals(datetimePart + "-fake-backup.zip.enc", status.getFilename());
        var backupFile = migrationService.getBackupsRoot().resolve(status.getFilename());
        assertTrue(Files.exists(backupFile));
        try (var input = Files.newInputStream(backupFile)) {
            assertEquals("HALOENC1", new String(input.readNBytes(8), UTF_8));
        }
    }

    @Test
    void restoreEncryptedBackupTest() throws Exception {
        var backupFile = createEncryptedBackup("secret");
        var workdir = tempDir.resolve("workdir-for-restoration");
        Files.createDirectory(workdir);

        var expectStore = createExtensionStore("fake-extension-store", "fake-data");
        expectStore.setVersion(null);
        when(haloProperties.getWorkDir()).thenReturn(workdir);
        when(repository.deleteAll()).thenReturn(Mono.empty());
        when(repository.saveAll(List.of(expectStore))).thenReturn(Flux.empty());
        var tx = mock(ReactiveTransaction.class);
        when(txManager.getReactiveTransaction(any())).thenReturn(Mono.just(tx));
        when(txManager.commit(tx)).thenReturn(Mono.empty());

        var content = DataBufferUtils.read(
                backupFile, DefaultDataBufferFactory.sharedInstance, 2048, StandardOpenOption.READ);
        StepVerifier.create(migrationService.restore(content, "secret")).verifyComplete();
        verify(repository).deleteAll();
        verify(repository).saveAll(List.of(expectStore));
        assertEquals("halo", Files.readString(workdir.resolve("fake-file")));
    }

    @Test
    void restoreEncryptedBackupWithoutPasswordTest() throws Exception {
        var backupFile = createEncryptedBackup("secret");
        var content = DataBufferUtils.read(
                backupFile, DefaultDataBufferFactory.sharedInstance, 2048, StandardOpenOption.READ);
        StepVerifier.create(migrationService.restore(content, null))
                .expectError(BackupPasswordRequiredException.class)
                .verify();
    }

    @Test
    void restoreEncryptedBackupWithWrongPasswordTest() throws Exception {
        var backupFile = createEncryptedBackup("secret");
        var content = DataBufferUtils.read(
                backupFile, DefaultDataBufferFactory.sharedInstance, 2048, StandardOpenOption.READ);
        StepVerifier.create(migrationService.restore(content, "wrong-password"))
                .expectErrorSatisfies(e -> {
                    assertInstanceOf(BackupMalformedException.class, e);
                    var ex = (BackupMalformedException) e;
                    assertEquals("problemDetail.migration.backup.invalidPassword", ex.getDetailMessageCode());
                })
                .verify();
    }

    @Test
    void restoreEncryptedBackupWithManyEntriesTest() throws Exception {
        var backupFile = createEncryptedBackup("secret", 50);
        var workdir = tempDir.resolve("workdir-for-restoration");
        Files.createDirectory(workdir);

        var expectStore = createExtensionStore("fake-extension-store", "fake-data");
        expectStore.setVersion(null);
        when(haloProperties.getWorkDir()).thenReturn(workdir);
        when(repository.deleteAll()).thenReturn(Mono.empty());
        when(repository.saveAll(List.of(expectStore))).thenReturn(Flux.empty());
        var tx = mock(ReactiveTransaction.class);
        when(txManager.getReactiveTransaction(any())).thenReturn(Mono.just(tx));
        when(txManager.commit(tx)).thenReturn(Mono.empty());

        var content = DataBufferUtils.read(
                backupFile, DefaultDataBufferFactory.sharedInstance, 2048, StandardOpenOption.READ);
        StepVerifier.create(migrationService.restore(content, "secret")).verifyComplete();
        assertEquals("halo", Files.readString(workdir.resolve("fake-file")));
        for (int i = 0; i < 50; i++) {
            assertEquals("extra-" + i, Files.readString(workdir.resolve("extra-" + i + ".txt")));
        }
    }

    @Test
    void restoreEncryptedBackupWithManyEntriesAndWrongPasswordTest() throws Exception {
        var backupFile = createEncryptedBackup("secret", 50);
        var content = DataBufferUtils.read(
                backupFile, DefaultDataBufferFactory.sharedInstance, 2048, StandardOpenOption.READ);
        StepVerifier.create(migrationService.restore(content, "wrong-password"))
                .expectErrorSatisfies(e -> {
                    assertInstanceOf(BackupMalformedException.class, e);
                    var ex = (BackupMalformedException) e;
                    assertEquals("problemDetail.migration.backup.invalidPassword", ex.getDetailMessageCode());
                })
                .verify();
    }

    @Test
    void restoreEncryptedBackupWithManyEntriesAndTamperedCiphertextTest() throws Exception {
        var backupFile = createEncryptedBackup("secret", 50);
        var bytes = Files.readAllBytes(backupFile);
        bytes[bytes.length - 1] ^= 1;
        Files.write(backupFile, bytes);

        var content = DataBufferUtils.read(
                backupFile, DefaultDataBufferFactory.sharedInstance, 2048, StandardOpenOption.READ);
        StepVerifier.create(migrationService.restore(content, "secret"))
                .expectErrorSatisfies(e -> {
                    assertInstanceOf(BackupMalformedException.class, e);
                    var ex = (BackupMalformedException) e;
                    assertEquals("problemDetail.migration.backup.invalidPassword", ex.getDetailMessageCode());
                })
                .verify();
    }

    @Test
    void cleanupBackupTest() throws IOException {
        var backupFile = tempDir.resolve("workdir").resolve("backups").resolve("backup.zip");
        Files.createDirectories(backupFile.getParent());
        Files.createFile(backupFile);

        when(backupRoot.get()).thenReturn(tempDir.resolve("workdir").resolve("backups"));
        var backup = createSucceededBackup("fake-backup", "backup.zip");
        StepVerifier.create(migrationService.cleanup(backup)).verifyComplete();
        verify(haloProperties, never()).getWorkDir();
        verify(backupRoot).get();
        assertTrue(Files.notExists(backupFile));
    }

    @Test
    void cleanupBackupWithNoFilename() {
        var backup = createSucceededBackup("fake-backup", null);
        StepVerifier.create(migrationService.cleanup(backup)).verifyComplete();
        verify(haloProperties, never()).getWorkDir();
        verify(backupRoot, never()).get();
    }

    @Test
    void downloadBackupTest() throws IOException {
        var backupFile = tempDir.resolve("workdir").resolve("backups").resolve("backup.zip");
        Files.createDirectories(backupFile.getParent());
        Files.writeString(backupFile, "this is a backup file.", StandardOpenOption.CREATE_NEW);
        when(backupRoot.get()).thenReturn(tempDir.resolve("workdir").resolve("backups"));
        var backup = createSucceededBackup("fake-backup", "backup.zip");

        StepVerifier.create(migrationService.download(backup))
                .assertNext(resource -> {
                    assertEquals("backup.zip", resource.getFilename());
                    try {
                        var content = resource.getContentAsString(UTF_8);
                        assertEquals("this is a backup file.", content);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                })
                .verifyComplete();

        verify(haloProperties, never()).getWorkDir();
        verify(backupRoot).get();
    }

    @Test
    void downloadBackupWhichDoesNotExist() {
        var backup = createSucceededBackup("fake-backup", "backup.zip");
        when(backupRoot.get()).thenReturn(tempDir.resolve("workdir").resolve("backups"));

        StepVerifier.create(migrationService.download(backup))
                .expectError(NotFoundException.class)
                .verify();
        verify(haloProperties, never()).getWorkDir();
        verify(backupRoot).get();
    }

    @Test
    void getBackupFilesTest() throws Exception {
        var now = Instant.now();
        var backup1 = tempDir.resolve("backup1.zip");
        Files.writeString(backup1, "fake-content");
        Files.setLastModifiedTime(backup1, FileTime.from(now));

        var backup2 = tempDir.resolve("backup2.zip");
        Files.writeString(backup2, "fake--content");
        Files.setLastModifiedTime(backup2, FileTime.from(now.plus(Duration.ofSeconds(1))));

        var backup3 = tempDir.resolve("backup3.not-a-zip");
        Files.writeString(backup3, "fake-content");
        Files.setLastModifiedTime(backup3, FileTime.from(now.plus(Duration.ofSeconds(2))));
        when(backupRoot.get()).thenReturn(tempDir);

        migrationService.afterPropertiesSet();
        migrationService
                .getBackupFiles()
                .as(StepVerifier::create)
                .assertNext(backupFile -> {
                    assertEquals("backup2.zip", backupFile.getFilename());
                    assertEquals(13, backupFile.getSize());
                    assertEquals(now.plus(Duration.ofSeconds(1)), backupFile.getLastModifiedTime());
                })
                .assertNext(backupFile -> {
                    assertEquals("backup1.zip", backupFile.getFilename());
                    assertEquals(12, backupFile.getSize());
                    assertEquals(now, backupFile.getLastModifiedTime());
                })
                .verifyComplete();
    }

    @Test
    void getBackupFileTest() throws Exception {
        var now = Instant.now();
        Files.writeString(tempDir.resolve("backup.zip"), "fake-content");
        Files.setLastModifiedTime(tempDir.resolve("backup.zip"), FileTime.from(now));
        when(backupRoot.get()).thenReturn(tempDir);

        migrationService.afterPropertiesSet();
        migrationService
                .getBackupFile("backup.zip")
                .as(StepVerifier::create)
                .assertNext(backupFile -> {
                    assertEquals("backup.zip", backupFile.getFilename());
                    assertEquals(12, backupFile.getSize());
                    assertEquals(now, backupFile.getLastModifiedTime());
                })
                .verifyComplete();

        migrationService
                .getBackupFile("backup-not-exist.zip")
                .as(StepVerifier::create)
                .verifyComplete();
    }

    Backup createSucceededBackup(String name, String filename) {
        var metadata = new Metadata();
        metadata.setName(name);
        var backup = new Backup();
        backup.setMetadata(metadata);
        var status = backup.getStatus();
        status.setPhase(Backup.Phase.SUCCEEDED);
        status.setCompletionTimestamp(Instant.now());
        status.setFilename(filename);
        status.setSize(1024L);
        return backup;
    }

    Backup createRunningBackup(String name, Instant startTimestamp) {
        var metadata = new Metadata();
        metadata.setName(name);
        var backup = new Backup();
        backup.setMetadata(metadata);
        var status = backup.getStatus();
        status.setPhase(Backup.Phase.RUNNING);
        status.setStartTimestamp(startTimestamp);
        return backup;
    }

    Path createEncryptedBackup(String password) throws Exception {
        return createEncryptedBackup(password, 0);
    }

    Path createEncryptedBackup(String password, int extraFiles) throws Exception {
        var unpackedBackup = getClass().getClassLoader().getResource("backups/backup-for-restoration");
        assertNotNull(unpackedBackup);
        var backupSource = tempDir.resolve("backup-source");
        Files.createDirectories(backupSource.resolve("workdir"));
        var unpackedPath = Path.of(unpackedBackup.toURI());
        Files.copy(unpackedPath.resolve("extensions.data"), backupSource.resolve("extensions.data"));
        Files.copy(
                unpackedPath.resolve("workdir").resolve("fake-file"),
                backupSource.resolve("workdir").resolve("fake-file"));
        for (int i = 0; i < extraFiles; i++) {
            Files.writeString(backupSource.resolve("workdir").resolve("extra-" + i + ".txt"), "extra-" + i);
        }
        var plainBackup = tempDir.resolve("plain-backup.zip");
        FileUtils.zip(backupSource, plainBackup);
        var encryptedBackup = tempDir.resolve("encrypted-backup.zip.enc");
        try (var output = BackupEncryption.encrypt(Files.newOutputStream(encryptedBackup), password)) {
            Files.copy(plainBackup, output);
        }
        return encryptedBackup;
    }

    ExtensionStore createExtensionStore(String name, String data) {
        var store = new ExtensionStore();
        store.setName(name);
        store.setData(data.getBytes(UTF_8));
        store.setVersion(1024L);
        return store;
    }
}
