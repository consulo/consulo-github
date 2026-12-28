// Copyright 2000-2021 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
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

import consulo.accountManagement.oauth.AcquireCredentialsResult;
import consulo.accountManagement.oauth.ErrorAcquireCredentialsResult;
import consulo.accountManagement.oauth.OAuthCredentials;
import consulo.accountManagement.oauth.OAuthCredentialsAcquirer;
import consulo.accountManagement.oauth.SimpleOAuthCredentials;
import consulo.accountManagement.oauth.SuccessAcquireCredentialsResult;
import consulo.application.Application;
import consulo.github.localize.GithubLocalize;
import consulo.http.HttpMethod;
import consulo.http.HttpRequestBuilderFactory;
import consulo.http.client.HttpApiResponse;
import consulo.logging.Logger;
import consulo.util.io.Url;
import org.jetbrains.plugins.github.api.GithubApiContentHelper;

import java.io.IOException;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.security.GeneralSecurityException;
import java.util.Map;

/**
 * Takes the encrypted token from the service by the id passed to the IDE callback, and decrypts it
 */
public class GHOAuthCredentialsAcquirer implements OAuthCredentialsAcquirer<OAuthCredentials> {
    private static final Logger LOG = Logger.getInstance(GHOAuthCredentialsAcquirer.class);

    private final Url myServiceUrl;
    private final GHOAuthKeyPair myKeyPair;

    GHOAuthCredentialsAcquirer(Url serviceUrl, GHOAuthKeyPair keyPair) {
        myServiceUrl = serviceUrl;
        myKeyPair = keyPair;
    }

    @Override
    public AcquireCredentialsResult<OAuthCredentials> acquireCredentials(String tokenRequestId) {
        try {
            HttpApiResponse<String> response = requestToken(tokenRequestId);
            if (response.statusCode() == HttpURLConnection.HTTP_NOT_FOUND) {
                return new ErrorAcquireCredentialsResult<>(GithubLocalize.loginOauthTokenExpired().get());
            }
            if (response.statusCode() != HttpURLConnection.HTTP_OK) {
                return new ErrorAcquireCredentialsResult<>(GithubLocalize.loginOauthServiceError(response.statusCode()).get());
            }

            Map<String, String> body = GithubApiContentHelper.readJsonMap(new StringReader(response.body()));
            String encryptedToken = body.get("encrypted_token");
            if (encryptedToken == null) {
                return new ErrorAcquireCredentialsResult<>(GithubLocalize.loginOauthInvalidToken().get());
            }
            return new SuccessAcquireCredentialsResult<>(new SimpleOAuthCredentials(myKeyPair.decrypt(encryptedToken, tokenRequestId)));
        }
        catch (IOException | GeneralSecurityException | IllegalArgumentException e) {
            LOG.warn("Cannot acquire GitHub token", e);
            return new ErrorAcquireCredentialsResult<>(GithubLocalize.loginOauthInvalidToken().get());
        }
    }

    private HttpApiResponse<String> requestToken(String tokenRequestId) throws IOException {
        Url url = myServiceUrl.resolve("token").addParameters(Map.of("tokenRequestId", tokenRequestId));
        HttpRequestBuilderFactory factory = Application.get().getInstance(HttpRequestBuilderFactory.class);
        return factory.newBuilder(url.toExternalForm(), HttpMethod.GET)
            .accept("application/json")
            .allowErrorCodes(true)
            .connect(request -> new HttpApiResponse<>(
                request.getURL(),
                request.statusCode(),
                request.responseHeaders(),
                request.readString(null)
            ));
    }
}
