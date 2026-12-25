package run.halo.app.theme.finders.vo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import run.halo.app.core.extension.User;
import run.halo.app.extension.Metadata;
import run.halo.app.infra.utils.JacksonUtils;

class ContributorVoTest {

    @Test
    void fromShouldSanitizeMetadataWithoutModifyingUser() {
        var creationTimestamp = Instant.parse("2024-01-01T00:00:00Z");
        var metadata = new Metadata();
        metadata.setName("alice");
        metadata.setGenerateName("alice-");
        metadata.setLabels(Map.of("public-label", "value"));
        metadata.setAnnotations(new HashMap<>(Map.of(
                User.EMAIL_TO_VERIFY,
                "alice@example.com",
                User.ROLE_NAMES_ANNO,
                "[\"admin\"]",
                "internal-flag",
                "secret")));
        metadata.setVersion(42L);
        metadata.setCreationTimestamp(creationTimestamp);
        metadata.setDeletionTimestamp(Instant.parse("2024-01-02T00:00:00Z"));
        metadata.setFinalizers(Set.of("system-protection"));

        var user = new User();
        user.setMetadata(metadata);
        user.setSpec(new User.UserSpec());
        user.getSpec().setDisplayName("Alice");
        user.getSpec().setAvatar("/avatars/alice.png");
        user.getSpec().setBio("Writer");
        user.setStatus(new User.UserStatus());
        user.getStatus().setPermalink("/authors/alice");

        var contributor = ContributorVo.from(user);

        assertThat(contributor.getName()).isEqualTo("alice");
        assertThat(contributor.getDisplayName()).isEqualTo("Alice");
        assertThat(contributor.getAvatar()).isEqualTo("/avatars/alice.png");
        assertThat(contributor.getBio()).isEqualTo("Writer");
        assertThat(contributor.getPermalink()).isEqualTo("/authors/alice");

        var sanitizedMetadata = contributor.getMetadata();
        assertThat(sanitizedMetadata).isNotSameAs(metadata);
        assertThat(sanitizedMetadata.getName()).isEqualTo("alice");
        assertThat(sanitizedMetadata.getCreationTimestamp()).isEqualTo(creationTimestamp);
        assertThat(sanitizedMetadata.getLabels()).isEqualTo(Map.of("public-label", "value"));
        assertThat(sanitizedMetadata.getLabels()).isNotSameAs(metadata.getLabels());
        assertThat(sanitizedMetadata.getAnnotations()).isNull();
        assertThat(sanitizedMetadata.getGenerateName()).isNull();
        assertThat(sanitizedMetadata.getVersion()).isNull();
        assertThat(sanitizedMetadata.getDeletionTimestamp()).isNull();
        assertThat(sanitizedMetadata.getFinalizers()).isNull();

        assertThat(JacksonUtils.objectToJson(contributor))
                .doesNotContain(User.EMAIL_TO_VERIFY, User.ROLE_NAMES_ANNO, "\"annotations\"");

        assertThat(metadata.getAnnotations())
                .containsEntry(User.EMAIL_TO_VERIFY, "alice@example.com")
                .containsEntry(User.ROLE_NAMES_ANNO, "[\"admin\"]")
                .containsEntry("internal-flag", "secret");
        assertThat(metadata.getLabels()).containsExactlyEntriesOf(Map.of("public-label", "value"));
        assertThat(metadata.getGenerateName()).isEqualTo("alice-");
        assertThat(metadata.getVersion()).isEqualTo(42L);
        assertThat(metadata.getDeletionTimestamp()).isEqualTo(Instant.parse("2024-01-02T00:00:00Z"));
        assertThat(metadata.getFinalizers()).containsExactly("system-protection");
    }
}
