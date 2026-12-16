package run.halo.app.infra;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import run.halo.app.extension.ConfigMap;
import run.halo.app.infra.SystemSetting.Comment;
import run.halo.app.infra.SystemSetting.ExtensionPointEnabled;
import run.halo.app.infra.utils.JsonUtils;
import tools.jackson.databind.json.JsonMapper;

class SystemSettingTest {

    @Nested
    class IncompleteUserPolicyTest {

        @Test
        void shouldDeserializeKnownPolicy() {
            var setting =
                    JsonMapper.shared().readValue("{\"incompleteUserPolicy\":\"readonly\"}", SystemSetting.User.class);

            assertEquals(SystemSetting.IncompleteUserPolicy.readonly, setting.getIncompleteUserPolicy());
        }

        @Test
        void shouldFallBackToOffForUnknownPolicy() {
            var setting =
                    JsonMapper.shared().readValue("{\"incompleteUserPolicy\":\"unknown\"}", SystemSetting.User.class);

            assertEquals(SystemSetting.IncompleteUserPolicy.off, setting.getIncompleteUserPolicy());
        }

        @Test
        void shouldNormalizeKnownPolicyIgnoringCaseAndSpaces() {
            var setting = JsonMapper.shared()
                    .readValue("{\"incompleteUserPolicy\":\" ReadOnly \"}", SystemSetting.User.class);

            assertEquals(SystemSetting.IncompleteUserPolicy.readonly, setting.getIncompleteUserPolicy());
        }

        @ParameterizedTest
        @ValueSource(strings = {"{}", "[]", "123", "true"})
        void shouldFallBackToOffForNonTextualPolicy(String value) {
            var setting =
                    JsonMapper.shared().readValue("{\"incompleteUserPolicy\":" + value + "}", SystemSetting.User.class);

            assertEquals(SystemSetting.IncompleteUserPolicy.off, setting.getIncompleteUserPolicy());
        }

        @Test
        void shouldKeepPolicyNullWhenAbsent() {
            var setting = JsonMapper.shared().readValue("{}", SystemSetting.User.class);

            assertNull(setting.getIncompleteUserPolicy());
        }

        @Test
        void shouldKeepPolicyNullWhenExplicitlyNull() {
            var setting = JsonMapper.shared().readValue("{\"incompleteUserPolicy\":null}", SystemSetting.User.class);

            assertNull(setting.getIncompleteUserPolicy());
        }
    }

    @Nested
    class ExtensionPointEnabledTest {

        @Test
        void deserializeTest() {
            var json = """
                    {
                      "run.halo.app.search.post.PostSearchService": [
                        "run.halo.app.search.post.LucenePostSearchService"
                      ]
                    }
                """;

            var enabled = JsonUtils.jsonToObject(json, ExtensionPointEnabled.class);
            assertTrue(enabled.containsKey("run.halo.app.search.post.PostSearchService"));
        }
    }

    @Test
    void shouldGetConfigFromJson() {
        var configMap = new ConfigMap();
        configMap.putDataItem("comment", """
            {"enable": true}
            """);
        var comment = SystemSetting.get(configMap.getData(), Comment.GROUP, Comment.class);
        assertTrue(comment.getEnable());
    }

    @Test
    void shouldGetNullIfKeyNotExist() {
        var configMap = new ConfigMap();
        configMap.setData(new HashMap<>());
        String fake = SystemSetting.get(configMap.getData(), "fake-key", String.class);
        assertNull(fake);
    }

    @Test
    void shouldGetConfigViaConversionService() {
        var configMap = new ConfigMap();
        configMap.putDataItem("int", "100");
        var integer = SystemSetting.get(configMap.getData(), "int", Integer.class);
        assertEquals(100, integer);
    }
}
