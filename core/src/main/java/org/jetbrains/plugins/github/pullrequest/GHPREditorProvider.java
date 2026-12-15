// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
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
package org.jetbrains.plugins.github.pullrequest;

import org.jspecify.annotations.Nullable;
import consulo.util.concurrent.coroutine.Coroutine;
import consulo.fileEditor.FileEditorRequest;
import consulo.annotation.component.ExtensionImpl;
import consulo.application.dumb.DumbAware;
import consulo.fileEditor.FileEditor;
import consulo.fileEditor.FileEditorPolicy;
import consulo.fileEditor.FileEditorProvider;
import consulo.project.Project;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.virtualFileSystem.VirtualFile;

@ExtensionImpl
public class GHPREditorProvider implements FileEditorProvider<FileEditorRequest<GHPRTimelineVirtualFile>>, DumbAware {
    @Override
    public Coroutine<FileEditorRequest<VirtualFile>, @Nullable FileEditorRequest<GHPRTimelineVirtualFile>> acceptAsync() {
        return FileEditorProvider.acceptFile(GHPRTimelineVirtualFile.class);
    }

    @RequiredUIAccess
    @Override
    public FileEditor create(FileEditorRequest<GHPRTimelineVirtualFile> request) {
        return new GHPRTimelineFileEditor(request.file());
    }

    @Override
    public String getEditorTypeId() {
        return "GHPR";
    }

    @Override
    public FileEditorPolicy getPolicy() {
        return FileEditorPolicy.HIDE_DEFAULT_EDITOR;
    }
}
