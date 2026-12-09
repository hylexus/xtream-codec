/*
 * Copyright 2024-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.hylexus.xtream.codec.ext.jt808.utils;

import io.netty.buffer.ByteBuf;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Codex (AI)
 */
class JtCryptoUtilTest {

    // SM4 密钥必须是 16 字节
    private static final byte[] SM4_KEY = "0123456789ABCDEF".getBytes();
    // AES-128 密钥 16 字节
    private static final byte[] AES_KEY = "ABCDEF0123456789".getBytes();
    // DES 密钥必须是 8 字节
    private static final byte[] DES_KEY = "01234567".getBytes();
    // IV 16 字节（AES/SM4 CBC）
    private static final byte[] IV_16 = "0123456789ABCDEF".getBytes();
    // IV 8 字节（DES CBC）
    private static final byte[] IV_8 = "01234567".getBytes();

    private static final byte[] PLAINTEXT = "Hello, JT808!   ".getBytes();

    // ---- SM4 ----

    @Test
    void sm4EcbEncryptAndDecryptRoundTrip() {
        final byte[] encrypted = JtCryptoUtil.SM4.ecbEncrypt(SM4_KEY, PLAINTEXT);
        assertNotNull(encrypted);
        final byte[] decrypted = JtCryptoUtil.SM4.ecbDecrypt(SM4_KEY, encrypted);
        assertArrayEquals(PLAINTEXT, decrypted);
    }

    @Test
    void sm4EcbEncryptedDiffersFromPlaintext() {
        final byte[] encrypted = JtCryptoUtil.SM4.ecbEncrypt(SM4_KEY, PLAINTEXT);
        // 密文不应与明文相同
        assertTrue(!Arrays.equals(PLAINTEXT, encrypted));
    }

    @Test
    void sm4EcbByteBufRoundTrip() {
        final byte[] original = PLAINTEXT.clone();
        final io.netty.buffer.ByteBuf plaintextBuf = io.netty.buffer.Unpooled.wrappedBuffer(original);
        final ByteBuf encryptedBuf = JtCryptoUtil.SM4.ecbEncrypt(SM4_KEY, plaintextBuf);
        assertNotNull(encryptedBuf);
        final ByteBuf decryptedBuf = JtCryptoUtil.SM4.ecbDecrypt(SM4_KEY, encryptedBuf);
        final byte[] decryptedBytes = new byte[decryptedBuf.readableBytes()];
        decryptedBuf.readBytes(decryptedBytes);
        assertArrayEquals(original, decryptedBytes);
    }

    @Test
    void sm4CbcEncryptAndDecryptRoundTrip() {
        final byte[] encrypted = JtCryptoUtil.SM4.cbcEncrypt(SM4_KEY, PLAINTEXT, IV_16);
        assertNotNull(encrypted);
        final byte[] decrypted = JtCryptoUtil.SM4.cbcDecrypt(SM4_KEY, encrypted, IV_16);
        assertArrayEquals(PLAINTEXT, decrypted);
    }

    @Test
    void sm4CbcEncryptedDiffersFromEcbEncrypted() {
        final byte[] ecb = JtCryptoUtil.SM4.ecbEncrypt(SM4_KEY, PLAINTEXT);
        final byte[] cbc = JtCryptoUtil.SM4.cbcEncrypt(SM4_KEY, PLAINTEXT, IV_16);
        assertTrue(!Arrays.equals(ecb, cbc));
    }

    // ---- AES ----

    @Test
    void aesEcbEncryptAndDecryptRoundTrip() {
        final byte[] encrypted = JtCryptoUtil.AES.ecbEncrypt(AES_KEY, PLAINTEXT);
        assertNotNull(encrypted);
        final byte[] decrypted = JtCryptoUtil.AES.ecbDecrypt(AES_KEY, encrypted);
        assertArrayEquals(PLAINTEXT, decrypted);
    }

    @Test
    void aesCbcEncryptAndDecryptRoundTrip() {
        final byte[] encrypted = JtCryptoUtil.AES.cbcEncrypt(AES_KEY, PLAINTEXT, IV_16);
        assertNotNull(encrypted);
        final byte[] decrypted = JtCryptoUtil.AES.cbcDecrypt(AES_KEY, encrypted, IV_16);
        assertArrayEquals(PLAINTEXT, decrypted);
    }

    @Test
    void aesDecryptWithWrongKeyProducesGarbage() {
        final byte[] encrypted = JtCryptoUtil.AES.ecbEncrypt(AES_KEY, PLAINTEXT);
        final byte[] wrongKey = "XXXXXXXXXXXXXXXX".getBytes();
        // 错误密钥可能抛异常也可能产生乱码，两者都是合法的失败表现
        boolean failed = false;
        try {
            final byte[] decrypted = JtCryptoUtil.AES.ecbDecrypt(wrongKey, encrypted);
            failed = Arrays.equals(PLAINTEXT, decrypted);
        } catch (JtCryptoUtil.JtCryptoException e) {
            failed = false;
        }
        assertTrue(!failed, "错误密钥解密不应还原出明文");
    }

    // ---- DES ----

    @Test
    void desEcbEncryptAndDecryptRoundTrip() {
        final byte[] plaintext = "Hello!!".getBytes(); // DES 块大小 8 字节
        final byte[] encrypted = JtCryptoUtil.DES.ecbEncrypt(DES_KEY, plaintext);
        assertNotNull(encrypted);
        final byte[] decrypted = JtCryptoUtil.DES.ecbDecrypt(DES_KEY, encrypted);
        assertArrayEquals(plaintext, decrypted);
    }

    @Test
    void desCbcEncryptAndDecryptRoundTrip() {
        final byte[] plaintext = "Hello!!".getBytes();
        final byte[] encrypted = JtCryptoUtil.DES.cbcEncrypt(DES_KEY, plaintext, IV_8);
        assertNotNull(encrypted);
        final byte[] decrypted = JtCryptoUtil.DES.cbcDecrypt(DES_KEY, encrypted, IV_8);
        assertArrayEquals(plaintext, decrypted);
    }

    // ---- RSA ----

    @Test
    void rsaEncryptAndDecryptRoundTrip() {
        final var keyPair = JtCryptoUtil.RSA.generateKeyPair(2048);
        assertNotNull(keyPair);
        final byte[] plaintext = "RSA-test".getBytes();
        final byte[] encrypted = JtCryptoUtil.RSA.encrypt(plaintext, keyPair.getPublic());
        assertNotNull(encrypted);
        final byte[] decrypted = JtCryptoUtil.RSA.decrypt(encrypted, keyPair.getPrivate());
        assertArrayEquals(plaintext, decrypted);
    }

    @Test
    void rsaKeyPairGenerationProducesDifferentKeysEachTime() {
        final var kp1 = JtCryptoUtil.RSA.generateKeyPair(1024);
        final var kp2 = JtCryptoUtil.RSA.generateKeyPair(1024);
        assertTrue(!Arrays.equals(kp1.getPublic().getEncoded(), kp2.getPublic().getEncoded()));
    }

    // ---- 异常封装 ----

    @Test
    void sm4EcbDecryptWithInvalidDataThrowsJtCryptoException() {
        // 长度不是块大小倍数的数据应触发 JtCryptoException
        assertThrows(JtCryptoUtil.JtCryptoException.class,
                () -> JtCryptoUtil.SM4.ecbDecrypt(SM4_KEY, new byte[]{1, 2, 3}));
    }
}
