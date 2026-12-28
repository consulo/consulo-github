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

import consulo.accountManagement.oauth.OAuthCredentials;
import consulo.accountManagement.oauth.OAuthCredentialsAcquirer;
import consulo.accountManagement.oauth.OAuthRequest;
import consulo.accountManagement.oauth.OAuthRequestWithResult;
import consulo.accountManagement.oauth.OAuthResult;
import consulo.accountManagement.oauth.OAuthServiceBase;
import consulo.annotation.component.ComponentScope;
import consulo.annotation.component.ServiceAPI;
import consulo.annotation.component.ServiceImpl;
import consulo.application.Application;
import consulo.application.util.concurrent.AppExecutorUtil;
import consulo.builtinWebServer.BuiltInServerManager;
import consulo.ui.UIAccess;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.util.io.Url;
import consulo.util.io.Urls;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Login to github.com in the browser via <a href="https://gh.consulo.app">gh.consulo.app</a>
 */
@Singleton
@ServiceAPI(ComponentScope.APPLICATION)
@ServiceImpl
public class GHOAuthService extends OAuthServiceBase<OAuthCredentials> {
    private static final String SERVICE_NAME = "github/oauth";

    private static final String SERVICE_URL_PROPERTY = "consulo.github.oauth.service.url";
    private static final String DEFAULT_SERVICE_URL = "https://gh.consulo.app/auth/github";

    public static GHOAuthService getInstance() {
        return Application.get().getInstance(GHOAuthService.class);
    }

    private static Url getServiceUrl() {
        return Objects.requireNonNull(Urls.newFromEncoded(System.getProperty(SERVICE_URL_PROPERTY, DEFAULT_SERVICE_URL)));
    }

    @Override
    public String getName() {
        return SERVICE_NAME;
    }

    @RequiredUIAccess
    public CompletableFuture<OAuthCredentials> authorize() {
        UIAccess uiAccess = UIAccess.current();
        return CompletableFuture.supplyAsync(GHOAuthKeyPair::generate, AppExecutorUtil.getAppExecutorService())
            .thenComposeAsync(keyPair -> {
                cancelCurrentRequest();
                return authorize(new GHOAuthRequest(getServiceUrl(), keyPair));
            }, uiAccess);
    }

    /**
     * The service does not call the IDE back if the user closed the page or denied the access. Without the cancel, next login would
     * wait for the abandoned one and never open the browser.
     */
    private void cancelCurrentRequest() {
        OAuthRequestWithResult<OAuthCredentials> current = myCurrentRequest.get();
        if (current != null) {
            current.result().cancel(false);
        }
    }

    @Override
    public @Nullable OAuthResult<OAuthCredentials> handleOAuthServerCallback(String path, Map<String, List<String>> parameters) {
        List<String> tokenRequestId = parameters.get("tokenRequestId");
        return super.handleOAuthServerCallback(path, tokenRequestId == null ? parameters : Map.of("code", tokenRequestId));
    }

    @Override
    public void revokeToken(String token) {
        throw new UnsupportedOperationException("Not yet implemented");
    }

    private static final class GHOAuthRequest implements OAuthRequest<OAuthCredentials> {
        private final Url myServiceUrl;
        private final GHOAuthKeyPair myKeyPair;
        private final OAuthCredentialsAcquirer<OAuthCredentials> myCredentialsAcquirer;

        private GHOAuthRequest(Url serviceUrl, GHOAuthKeyPair keyPair) {
            myServiceUrl = serviceUrl;
            myKeyPair = keyPair;
            myCredentialsAcquirer = new GHOAuthCredentialsAcquirer(serviceUrl, keyPair);
        }

        private int getPort() {
            return BuiltInServerManager.getInstance().getPort();
        }

        @Override
        public Url getAuthorizationCodeUrl() {
            return Objects.requireNonNull(Urls.newFromEncoded("http://127.0.0.1:" + getPort() + "/api/" + SERVICE_NAME + "/authorization_code"));
        }

        @Override
        public OAuthCredentialsAcquirer<OAuthCredentials> getCredentialsAcquirer() {
            return myCredentialsAcquirer;
        }

        @Override
        public Url getAuthUrlWithParameters() {
            return myServiceUrl.addParameters(Map.of(
                "callbackUrl", getAuthorizationCodeUrl().toExternalForm(),
                "publicKey", myKeyPair.getPublicKey()
            ));
        }
    }
}
