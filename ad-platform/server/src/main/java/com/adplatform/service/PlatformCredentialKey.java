package com.adplatform.service;

import com.adplatform.dao.CredentialDao;
import java.io.IOException;
import java.net.URI;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;
import java.util.function.BooleanSupplier;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.stereotype.Component;

@Component
@DependsOnDatabaseInitialization
public class PlatformCredentialKey {
    private final byte[] bytes;

    public PlatformCredentialKey(CredentialDao dao, @Value("${app.credential-key}") String configured,
                                 @Value("${spring.datasource.url}") String databaseUrl) {
        if (!configured.isBlank()) {
            bytes = decode(configured, "AD_PLATFORM_CREDENTIAL_KEY");
            return;
        }
        if (!isLocalDatabase(databaseUrl)) {
            throw new IllegalStateException("非本地数据库须配置 AD_PLATFORM_CREDENTIAL_KEY");
        }
        Path directory = Path.of(System.getProperty("user.home"), ".ad-ecosystem", "ad-platform");
        bytes = loadOrCreate(directory, dao::hasIssuedCredentials);
    }

    SecretKeySpec forAlgorithm(String algorithm) {
        return new SecretKeySpec(bytes, algorithm);
    }

    static boolean isLocalDatabase(String databaseUrl) {
        if (!databaseUrl.startsWith("jdbc:postgresql://")) return false;
        String host;
        try {
            host = URI.create(databaseUrl.substring("jdbc:".length())).getHost();
        } catch (IllegalArgumentException exception) {
            return false;
        }
        return host != null && (host.equalsIgnoreCase("localhost")
            || Set.of("127.0.0.1", "[::1]").contains(host));
    }

    static byte[] loadOrCreate(Path directory, BooleanSupplier hasIssuedCredentials) {
        Path keyFile = directory.resolve("credential.key");
        try {
            Files.createDirectories(directory);
            try (var channel = FileChannel.open(directory.resolve("credential.lock"),
                     StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 var lock = channel.lock()) {
                if (!Files.notExists(keyFile)) {
                    return decode(Files.readString(keyFile), keyFile.toString());
                }
                if (hasIssuedCredentials.getAsBoolean()) {
                    throw new IllegalStateException("已有站点凭证，须恢复原凭证密钥文件或设置原 AD_PLATFORM_CREDENTIAL_KEY");
                }
                byte[] key = new byte[32];
                new SecureRandom().nextBytes(key);
                save(keyFile, Base64.getEncoder().encodeToString(key));
                return key;
            }
        } catch (IOException exception) {
            throw new IllegalStateException("无法读取或保存本地凭证密钥：" + keyFile, exception);
        }
    }

    private static void save(Path keyFile, String encoded) throws IOException {
        Path directory = keyFile.getParent();
        Path temporary = Files.getFileStore(directory).supportsFileAttributeView("posix")
            ? Files.createTempFile(directory, "credential-", ".key",
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
            : Files.createTempFile(directory, "credential-", ".key");
        try {
            Files.writeString(temporary, encoded);
            Files.move(temporary, keyFile, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static byte[] decode(String encoded, String source) {
        try {
            byte[] decoded = Base64.getDecoder().decode(encoded.strip());
            if (decoded.length == 32) return decoded;
        } catch (IllegalArgumentException ignored) {
            // Report the source without including its contents.
        }
        throw new IllegalStateException("凭证密钥须为 32 字节随机值的 Base64 编码：" + source);
    }
}
