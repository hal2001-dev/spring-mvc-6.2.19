package com.example.board.common.crypto;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.core.io.support.PropertySourceFactory;
import org.springframework.core.io.support.ResourcePropertySource;

/**
 * {@code @PropertySource(factory = EncryptablePropertySourceFactory.class)} — 파일 값 중 {@code ENC(...)} 를 복호화한다.
 *
 * <ul>
 *   <li>복호화는 값을 처음 읽을 때 한 번 (결과는 메모리에만 캐시, 로그에 남기지 않음)</li>
 *   <li>ENC 값이 있는데 마스터 비밀번호가 없거나 틀리면, 그 값을 쓰는 빈 생성 시점에 기동 실패 (어떤 키인지 알려 줌)</li>
 *   <li>시스템 속성·환경 변수로 덮어쓴 값은 이 소스를 거치지 않는다 (그쪽은 비밀 관리 도구가 맡는다)</li>
 * </ul>
 */
public class EncryptablePropertySourceFactory implements PropertySourceFactory {

    @Override
    public PropertySource<?> createPropertySource(String name, EncodedResource resource) throws IOException {
        ResourcePropertySource source = name != null
                ? new ResourcePropertySource(name, resource)
                : new ResourcePropertySource(resource);
        return new Decrypting(source);
    }

    /** 원래 소스를 감싸 ENC 값만 복호화. 이름은 그대로 (시스템 정보 화면의 출처 표시). */
    public static final class Decrypting extends EnumerablePropertySource<ResourcePropertySource> {

        private final Map<String, String> decrypted = new ConcurrentHashMap<>();
        private volatile ConfigCrypto crypto;

        Decrypting(ResourcePropertySource source) {
            super(source.getName(), source);
        }

        @Override
        public String[] getPropertyNames() {
            return source.getPropertyNames();
        }

        @Override
        public Object getProperty(String name) {
            Object value = source.getProperty(name);
            if (!(value instanceof String s) || !ConfigCrypto.isEncrypted(s)) {
                return value;
            }
            return decrypted.computeIfAbsent(name, key -> {
                try {
                    return crypto().decrypt(s);
                } catch (IllegalStateException e) {
                    throw new IllegalStateException("설정 '" + key + "' 복호화 실패: " + e.getMessage(), e);
                }
            });
        }

        /** 파일에 적힌 원래 값 (ENC 그대로) — 화면 표시용. */
        public Object getRawProperty(String name) {
            return source.getProperty(name);
        }

        private ConfigCrypto crypto() {
            if (crypto == null) {
                ConfigCrypto found = ConfigCrypto.fromEnvironment();
                if (found == null) {
                    throw new IllegalStateException("암호화된 설정(ENC)이 있지만 마스터 비밀번호가 없습니다. 환경 변수 "
                            + ConfigCrypto.KEY_ENV + " 또는 -D" + ConfigCrypto.KEY_PROPERTY + " 를 설정하세요.");
                }
                crypto = found;
            }
            return crypto;
        }
    }
}
