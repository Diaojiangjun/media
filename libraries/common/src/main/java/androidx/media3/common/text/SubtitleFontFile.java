/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package androidx.media3.common.text;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import androidx.media3.common.util.UnstableApi;
import java.io.File;

/**
 * A face of a font file used to render subtitles.
 *
 * <p>Font collections ({@code .ttc} and {@code .otc} files) store several faces in one file, so a
 * face is identified by both the file and its index within that file. For standalone font files the
 * index is {@code 0}.
 */
@UnstableApi
public final class SubtitleFontFile {

  private final File file;
  private final int faceIndex;

  /**
   * Creates an instance.
   *
   * @param file The font file.
   * @param faceIndex The index of the face within the font file, which must not be negative.
   */
  public SubtitleFontFile(File file, int faceIndex) {
    checkArgument(faceIndex >= 0, "faceIndex must not be negative: %s", faceIndex);
    this.file = checkNotNull(file);
    this.faceIndex = faceIndex;
  }

  /** Returns the font file. */
  public File getFile() {
    return file;
  }

  /** Returns the index of the face within the font file. */
  public int getFaceIndex() {
    return faceIndex;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof SubtitleFontFile)) {
      return false;
    }
    SubtitleFontFile other = (SubtitleFontFile) o;
    return faceIndex == other.faceIndex && file.equals(other.file);
  }

  @Override
  public int hashCode() {
    return 31 * file.hashCode() + faceIndex;
  }

  @Override
  public String toString() {
    return "SubtitleFontFile{file=" + file + ", faceIndex=" + faceIndex + '}';
  }
}
