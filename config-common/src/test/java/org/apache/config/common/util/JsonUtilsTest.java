package org.apache.config.common.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class JsonUtilsTest {
    @Test
    void testMappers() {
        ObjectMapper json = JsonUtils.jsonMapper();
        ObjectMapper yaml = JsonUtils.yamlMapper();
        Assertions.assertNotNull(json);
        Assertions.assertNotNull(yaml);
    }
}
