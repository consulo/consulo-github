/*
 * Copyright 2013-2026 consulo.io
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.jetbrains.plugins.github.authentication;

import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.spec.MGF1ParameterSpec;
import java.util.Base64;

/**
 * One-time RSA key pair of a login. The service encrypts the token with the public key, the private key never leaves the IDE.
 */
final class GHOAuthKeyPair {
    private static final int KEY_BITS = 2048;

    private final PrivateKey myPrivateKey;
    private final String myPublicKey;

    private GHOAuthKeyPair(PrivateKey privateKey, String publicKey) {
        myPrivateKey = privateKey;
        myPublicKey = publicKey;
    }

    static GHOAuthKeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(KEY_BITS);
            KeyPair pair = generator.generateKeyPair();
            return new GHOAuthKeyPair(
                pair.getPrivate(),
                Base64.getUrlEncoder().withoutPadding().encodeToString(pair.getPublic().getEncoded())
            );
        }
        catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot generate RSA key", e);
        }
    }

    /**
     * @return base64url of the X.509 encoded public key
     */
    String getPublicKey() {
        return myPublicKey;
    }

    /**
     * @param tokenRequestId id the token was requested by, the service binds it to the encrypted token as the OAEP label
     */
    String decrypt(String encryptedToken, String tokenRequestId) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
        cipher.init(Cipher.DECRYPT_MODE, myPrivateKey, new OAEPParameterSpec(
            "SHA-256",
            "MGF1",
            MGF1ParameterSpec.SHA256,
            new PSource.PSpecified(tokenRequestId.getBytes(StandardCharsets.UTF_8))
        ));
        return new String(cipher.doFinal(Base64.getUrlDecoder().decode(encryptedToken)), StandardCharsets.UTF_8);
    }
}
