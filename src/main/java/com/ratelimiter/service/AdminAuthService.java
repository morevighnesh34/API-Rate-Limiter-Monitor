package com.ratelimiter.service;

import com.ratelimiter.dao.AdminUserDao;
import com.ratelimiter.model.AdminUser;
import com.ratelimiter.web.AuthenticatedAdmin;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class AdminAuthService {

    public static final String SESSION_ADMIN_KEY = "authenticatedAdmin";

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminAuthService.class);
    private static final String HASH_ALGORITHM = "pbkdf2_sha256";
    private static final String PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256";

    private final AdminUserDao adminUserDao;

    public AdminAuthService(AdminUserDao adminUserDao) {
        this.adminUserDao = adminUserDao;
    }

    public Optional<AuthenticatedAdmin> authenticate(String username, String password) {
        if (!StringUtils.hasText(username) || password == null || password.isEmpty()) {
            return Optional.empty();
        }

        Optional<AdminUser> userOptional = adminUserDao.findByUsername(username.trim());
        if (userOptional.isEmpty()) {
            return Optional.empty();
        }

        AdminUser user = userOptional.get();
        if (!user.isEnabled() || !matchesPassword(password, user.getPasswordHash())) {
            return Optional.empty();
        }

        try {
            adminUserDao.updateLastLogin(user.getUsername());
        } catch (RuntimeException exception) {
            LOGGER.warn("Could not update last login timestamp for {}: {}", user.getUsername(), exception.getMessage());
        }

        return Optional.of(AuthenticatedAdmin.from(user));
    }

    boolean matchesPassword(String rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }

        String[] parts = encodedPassword.split("\\$", -1);
        if (parts.length != 4 || !HASH_ALGORITHM.equals(parts[0])) {
            return false;
        }

        PBEKeySpec keySpec = null;
        try {
            int iterations = Integer.parseInt(parts[1]);
            if (iterations <= 0) {
                return false;
            }

            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expectedHash = Base64.getDecoder().decode(parts[3]);
            if (salt.length == 0 || expectedHash.length == 0) {
                return false;
            }

            keySpec = new PBEKeySpec(
                    rawPassword.toCharArray(),
                    salt,
                    iterations,
                    expectedHash.length * Byte.SIZE
            );
            SecretKeyFactory keyFactory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM);
            byte[] actualHash = keyFactory.generateSecret(keySpec).getEncoded();
            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            return false;
        } finally {
            if (keySpec != null) {
                keySpec.clearPassword();
            }
        }
    }
}