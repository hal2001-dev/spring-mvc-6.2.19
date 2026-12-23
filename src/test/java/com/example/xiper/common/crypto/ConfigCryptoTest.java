package com.example.xiper.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.xiper.system.service.Masking;
import com.example.xiper.system.service.SystemInfoService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;

class ConfigCryptoTest {

    static final ConfigCrypto CRYPTO = new ConfigCrypto("test-master-key".toCharArray());

    @AfterEach
    void clear() {
        System.clearProperty(ConfigCrypto.KEY_PROPERTY);
    }

    @Test
    void 암호화_복호화_왕복_매번_다른_암호문() {
        String a = CRYPTO.encrypt("p@ss=word;한글");
        String b = CRYPTO.encrypt("p@ss=word;한글");
        assertThat(a).startsWith("ENC(v1:").endsWith(")").isNotEqualTo(b);   // 무작위 salt·IV
        assertThat(CRYPTO.decrypt(a)).isEqualTo("p@ss=word;한글");
        assertThat(CRYPTO.decrypt("plain")).isEqualTo("plain");               // ENC 아니면 그대로
    }

    @Test
    void 키가_다르거나_값이_바뀌면_실패() {
        String enc = CRYPTO.encrypt("secret");
        assertThatThrownBy(() -> new ConfigCrypto("other-master-key".toCharArray()).decrypt(enc))
                .hasMessageContaining("마스터 비밀번호가 다르거나");

        byte[] raw = Base64.getDecoder().decode(enc.substring("ENC(v1:".length(), enc.length() - 1));
        raw[raw.length - 1] ^= 1;                                               // 한 비트 위조
        String tampered = "ENC(v1:" + Base64.getEncoder().encodeToString(raw) + ")";
        assertThatThrownBy(() -> CRYPTO.decrypt(tampered)).hasMessageContaining("손상");
        assertThatThrownBy(() -> CRYPTO.decrypt("ENC(v9:abc)")).hasMessageContaining("지원하지 않는");
        assertThatThrownBy(() -> new ConfigCrypto("short".toCharArray())).hasMessageContaining("8자");
    }

    @Test
    void 설정_파일의_ENC_값은_읽을_때_복호화(@TempDir Path dir) throws Exception {
        PropertySource<?> source = source(dir, "db.password=" + CRYPTO.encrypt("real-password") + "\nplain.key=value\n");

        // 키 없이 ENC 값을 읽으면 어떤 키인지·무엇을 설정할지 알려 주고 실패
        assertThatThrownBy(() -> source.getProperty("db.password"))
                .hasMessageContaining("db.password").hasMessageContaining(ConfigCrypto.KEY_ENV);
        assertThat(source.getProperty("plain.key")).isEqualTo("value");       // 평문 값은 키 없이도

        System.setProperty(ConfigCrypto.KEY_PROPERTY, "test-master-key");
        PropertySource<?> withKey = source(dir, "db.password=" + CRYPTO.encrypt("real-password") + "\n");
        assertThat(withKey.getProperty("db.password")).isEqualTo("real-password");
        assertThat(((EncryptablePropertySourceFactory.Decrypting) withKey).getRawProperty("db.password").toString())
                .startsWith("ENC(");
    }

    @Test
    void 시스템_정보_화면은_암호화_값을_복호화하지_않는다() throws Exception {
        System.setProperty(ConfigCrypto.KEY_PROPERTY, "test-master-key");
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addLast(new EncryptablePropertySourceFactory().createPropertySource(
                "class path resource [context.properties]",
                new EncodedResource(new org.springframework.core.io.ClassPathResource("context.properties"), StandardCharsets.UTF_8)));
        SystemInfoService service = new SystemInfoService(env, null, null, null, null, null, null, null) {
            @Override
            protected java.util.Map<String, String[]> readConfigFile() {
                java.util.Map<String, String[]> m = new java.util.LinkedHashMap<>();
                m.put("app.api-token", new String[]{CRYPTO.encrypt("tok"), ""});
                m.put("app.url", new String[]{CRYPTO.encrypt("https://x"), ""});
                return m;
            }
        };
        assertThat(service.config()).allSatisfy(c -> {
            assertThat(c.encrypted()).isTrue();
            assertThat(c.value()).isEqualTo(Masking.MASK);
            assertThat(c.fileValue()).isEqualTo(Masking.MASK);
        });
    }

    private static PropertySource<?> source(Path dir, String content) throws Exception {
        Path file = dir.resolve("context-" + System.nanoTime() + ".properties");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return new EncryptablePropertySourceFactory().createPropertySource("test", new EncodedResource(new FileSystemResource(file), StandardCharsets.UTF_8));
    }
}
