package com.example.board.common.crypto;

import java.io.BufferedReader;
import java.io.Console;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * context.properties 값 암호화. 파일에 {@code 키=ENC(v1:…)} 로 적으면 기동 시 복호화된다
 * ({@link EncryptablePropertySourceFactory}). 코드는 평소처럼 {@code @Value}·{@code env.getProperty}.
 *
 * <p><b>방식</b>: AES-256-GCM (기밀성 + 위조 검출). 키는 마스터 비밀번호에서 PBKDF2-HMAC-SHA256 으로 만들고,
 * 값마다 무작위 salt(16)·IV(12) — 같은 값을 두 번 암호화해도 결과가 다르다.
 * 형식: {@code ENC(v1:base64(salt | iv | 암호문+태그))}. v1 은 나중에 방식을 바꿀 때 구분용.
 *
 * <p><b>마스터 비밀번호</b>: 환경 변수 {@value #KEY_ENV} 또는 시스템 속성 {@value #KEY_PROPERTY}.
 * 파일·소스·로그에 두지 않는다. 서버마다 운영 담당자가 설정 (배포 스크립트·서비스 설정 파일 권한 600).
 *
 * <p><b>암호화 도구</b> (값은 표준 입력으로 — 셸 기록에 평문이 남지 않게):
 * <pre>
 * export BOARD_CONFIG_KEY='마스터 비밀번호'
 * java -cp target/classes com.example.board.common.crypto.ConfigCrypto encrypt     # 값 입력 → ENC(...) 출력
 * java -cp target/classes com.example.board.common.crypto.ConfigCrypto decrypt     # 확인용 (운영 서버에서는 쓰지 말 것)
 * </pre>
 */
public final class ConfigCrypto {

    public static final String KEY_ENV = "BOARD_CONFIG_KEY";
    public static final String KEY_PROPERTY = "board.config.key";

    private static final String PREFIX = "ENC(";
    private static final String SUFFIX = ")";
    private static final String VERSION = "v1:";
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int KEY_BITS = 256;
    /** PBKDF2 반복 횟수 (OWASP 2023 권고 600,000). 값 하나 복호화에 수백 ms — 기동 시 몇 개뿐이라 괜찮다. */
    private static final int ITERATIONS = 600_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final char[] password;

    public ConfigCrypto(char[] password) {
        if (password == null || password.length < 8) {
            throw new IllegalArgumentException("설정 암호화 마스터 비밀번호는 8자 이상이어야 합니다.");
        }
        this.password = password.clone();
    }

    /** 환경 변수 → 시스템 속성 순서로 마스터 비밀번호를 찾는다. 없으면 null. */
    public static ConfigCrypto fromEnvironment() {
        String key = System.getenv(KEY_ENV);
        if (key == null || key.isEmpty()) {
            key = System.getProperty(KEY_PROPERTY);
        }
        return key == null || key.isEmpty() ? null : new ConfigCrypto(key.toCharArray());
    }

    public static boolean isEncrypted(String value) {
        return value != null && value.startsWith(PREFIX) && value.endsWith(SUFFIX);
    }

    public String encrypt(String plain) {
        try {
            byte[] salt = random(SALT_BYTES);
            byte[] iv = random(IV_BYTES);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(salt), new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = ByteBuffer.allocate(salt.length + iv.length + encrypted.length).put(salt).put(iv).put(encrypted).array();
            return PREFIX + VERSION + Base64.getEncoder().encodeToString(out) + SUFFIX;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("설정 값 암호화 실패", e);
        }
    }

    /** ENC(...) 가 아니면 그대로 돌려준다. 키가 틀리거나 값이 손상되면 예외 (값 내용은 메시지에 넣지 않는다). */
    public String decrypt(String value) {
        if (!isEncrypted(value)) {
            return value;
        }
        String body = value.substring(PREFIX.length(), value.length() - SUFFIX.length());
        if (!body.startsWith(VERSION)) {
            throw new IllegalStateException("지원하지 않는 암호화 형식입니다 (ENC(v1:…) 만 지원).");
        }
        try {
            byte[] all = Base64.getDecoder().decode(body.substring(VERSION.length()));
            if (all.length <= SALT_BYTES + IV_BYTES) {
                throw new IllegalStateException("암호화 값이 잘렸습니다.");
            }
            byte[] salt = Arrays.copyOfRange(all, 0, SALT_BYTES);
            byte[] iv = Arrays.copyOfRange(all, SALT_BYTES, SALT_BYTES + IV_BYTES);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(salt), new GCMParameterSpec(TAG_BITS, iv));
            byte[] plain = cipher.doFinal(all, SALT_BYTES + IV_BYTES, all.length - SALT_BYTES - IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("암호화 값의 Base64 형식이 잘못되었습니다.", e);
        } catch (javax.crypto.AEADBadTagException e) {
            throw new IllegalStateException("복호화 실패: 마스터 비밀번호가 다르거나 값이 손상되었습니다.", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("복호화 실패", e);
        }
    }

    private SecretKeySpec key(byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, KEY_BITS);
        try {
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return new SecretKeySpec(key, "AES");
        } finally {
            spec.clearPassword();
        }
    }

    private static byte[] random(int size) {
        byte[] bytes = new byte[size];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    // ================================================================= 명령행 도구

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !(args[0].equals("encrypt") || args[0].equals("decrypt"))) {
            System.err.println("사용법: ConfigCrypto encrypt|decrypt   (값은 표준 입력, 마스터 비밀번호는 환경 변수 " + KEY_ENV + ")");
            System.exit(2);
        }
        ConfigCrypto crypto = fromEnvironment();
        if (crypto == null) {
            System.err.println("환경 변수 " + KEY_ENV + " (또는 -D" + KEY_PROPERTY + ") 에 마스터 비밀번호를 설정하세요.");
            System.exit(2);
        }
        String input = readValue(args[0].equals("encrypt") ? "암호화할 값: " : "ENC(...) 값: ");
        System.out.println(args[0].equals("encrypt") ? crypto.encrypt(input) : crypto.decrypt(input.trim()));
    }

    /** 터미널이면 입력을 화면에 보이지 않게, 파이프면 한 줄 읽기. */
    private static String readValue(String prompt) throws Exception {
        Console console = System.console();
        if (console != null) {
            char[] value = console.readPassword(prompt);
            return value == null ? "" : new String(value);
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            return line == null ? "" : line;
        }
    }
}
