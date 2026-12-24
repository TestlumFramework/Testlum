package com.testlum.testing.framework.totp.util;

import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.model.global_config.TotpAlgorithm;
import lombok.RequiredArgsConstructor;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;

@RequiredArgsConstructor
class TotpGenerator {

    private static final int OFFSET_MASK = 0x0F;
    private static final int DECIMAL_RADIX = 10;

    private final byte[] key;
    private final TotpAlgorithm algorithm;
    private final int digits;

    String generate(final long timeStep) {
        byte[] hash = hash(timeStep);
        int offset = hash[hash.length - 1] & OFFSET_MASK;
        int binary = ByteBuffer.wrap(hash).getInt(offset) & Integer.MAX_VALUE;
        long code = binary % (long) Math.pow(DECIMAL_RADIX, digits);
        return String.format("%0" + digits + "d", code);
    }

    private byte[] hash(final long timeStep) {
        String macAlgorithm = "Hmac" + algorithm.value();
        try {
            Mac mac = Mac.getInstance(macAlgorithm);
            mac.init(new SecretKeySpec(key, macAlgorithm));
            return mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(timeStep).array());
        } catch (GeneralSecurityException e) {
            throw new DefaultFrameworkException(ExceptionMessage.TOTP_GENERATION_FAILED, e);
        }
    }
}
