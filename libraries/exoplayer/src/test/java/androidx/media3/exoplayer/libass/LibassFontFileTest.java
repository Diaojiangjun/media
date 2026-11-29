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
package androidx.media3.exoplayer.libass;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertThrows;

import androidx.media3.exoplayer.libass.LibassFontFile.Face;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

/** Unit test for {@link LibassFontFile}. */
@RunWith(JUnit4.class)
public final class LibassFontFileTest {

  private static final int SFNT_VERSION_TRUE_TYPE = 0x00010000;
  private static final int SFNT_VERSION_CFF = 0x4F54544F;
  private static final int SFNT_VERSION_APPLE_TRUE_TYPE = 0x74727565;
  private static final int TAG_NAME = 0x6E616D65;
  private static final int TAG_TTCF = 0x74746366;
  private static final int SFNT_HEADER_BYTES = 12;
  private static final int TABLE_RECORD_BYTES = 16;
  private static final int NAME_HEADER_BYTES = 6;
  private static final int NAME_RECORD_BYTES = 12;

  private static final int PLATFORM_UNICODE = 0;
  private static final int PLATFORM_MACINTOSH = 1;
  private static final int PLATFORM_WINDOWS = 3;
  private static final int LANGUAGE_ENGLISH = 0x0409;
  private static final int LANGUAGE_JAPANESE = 0x0411;

  private static final int NAME_ID_FAMILY = 1;
  private static final int NAME_ID_SUBFAMILY = 2;
  private static final int NAME_ID_TYPOGRAPHIC_FAMILY = 16;
  private static final int NAME_ID_TYPOGRAPHIC_SUBFAMILY = 17;

  @Rule public final TemporaryFolder temporaryFolder = new TemporaryFolder();

  @Test
  public void standaloneFont_returnsSingleFace() throws IOException {
    File file =
        writeFont(
            "single.ttf",
            createFont(windowsName(NAME_ID_FAMILY, "Noto Sans CJK SC"), windowsName(NAME_ID_SUBFAMILY, "Regular")));

    List<Face> faces = LibassFontFile.listFaces(file);

    assertThat(faces).hasSize(1);
    assertThat(faces.get(0).index).isEqualTo(0);
    assertThat(faces.get(0).inCollection).isFalse();
    assertThat(faces.get(0).familyName).isEqualTo("Noto Sans CJK SC");
    assertThat(faces.get(0).styleName).isEqualTo("Regular");
  }

  @Test
  public void fontWithoutStyleName_returnsNullStyleName() throws IOException {
    File file = writeFont("no-style.ttf", createFont(windowsName(NAME_ID_FAMILY, "Only Family")));

    List<Face> faces = LibassFontFile.listFaces(file);

    assertThat(faces).hasSize(1);
    assertThat(faces.get(0).familyName).isEqualTo("Only Family");
    assertThat(faces.get(0).styleName).isNull();
  }

  @Test
  public void collection_returnsEveryFace() throws IOException {
    byte[] regular =
        createFont(windowsName(NAME_ID_FAMILY, "Family A"), windowsName(NAME_ID_SUBFAMILY, "Regular"));
    byte[] bold =
        createFont(windowsName(NAME_ID_FAMILY, "Family B"), windowsName(NAME_ID_SUBFAMILY, "Bold"));
    File file = writeFont("collection.ttc", createCollection(regular, bold));

    List<Face> faces = LibassFontFile.listFaces(file);

    assertThat(faces).hasSize(2);
    assertThat(faces.get(0).index).isEqualTo(0);
    assertThat(faces.get(0).inCollection).isTrue();
    assertThat(faces.get(0).familyName).isEqualTo("Family A");
    assertThat(faces.get(0).styleName).isEqualTo("Regular");
    assertThat(faces.get(1).index).isEqualTo(1);
    assertThat(faces.get(1).inCollection).isTrue();
    assertThat(faces.get(1).familyName).isEqualTo("Family B");
    assertThat(faces.get(1).styleName).isEqualTo("Bold");
  }

  @Test
  public void collectionWithSingleFace_isReportedAsCollection() throws IOException {
    byte[] font = createFont(windowsName(NAME_ID_FAMILY, "Lonely"));
    File file = writeFont("single-face.ttc", createCollection(font));

    List<Face> faces = LibassFontFile.listFaces(file);

    assertThat(faces).hasSize(1);
    assertThat(faces.get(0).inCollection).isTrue();
  }

  @Test
  public void typographicNames_arePreferredOverLegacyNames() throws IOException {
    File file =
        writeFont(
            "typographic.ttf",
            createFont(
                windowsName(NAME_ID_FAMILY, "Legacy Family"),
                windowsName(NAME_ID_SUBFAMILY, "Legacy Style"),
                windowsName(NAME_ID_TYPOGRAPHIC_FAMILY, "Typographic Family"),
                windowsName(NAME_ID_TYPOGRAPHIC_SUBFAMILY, "Semibold")));

    Face face = LibassFontFile.listFaces(file).get(0);

    assertThat(face.familyName).isEqualTo("Typographic Family");
    assertThat(face.styleName).isEqualTo("Semibold");
  }

  @Test
  public void englishWindowsName_isPreferredOverOtherLanguages() throws IOException {
    File file =
        writeFont(
            "localized.ttf",
            createFont(
                name(PLATFORM_WINDOWS, 1, LANGUAGE_JAPANESE, NAME_ID_FAMILY, "日本語フォント"),
                name(PLATFORM_WINDOWS, 1, LANGUAGE_ENGLISH, NAME_ID_FAMILY, "English Family")));

    assertThat(LibassFontFile.listFaces(file).get(0).familyName).isEqualTo("English Family");
  }

  @Test
  public void windowsName_isPreferredOverUnicodeName() throws IOException {
    File file =
        writeFont(
            "platform.ttf",
            createFont(
                name(PLATFORM_UNICODE, 3, 0, NAME_ID_FAMILY, "Unicode Family"),
                windowsName(NAME_ID_FAMILY, "Windows Family")));

    assertThat(LibassFontFile.listFaces(file).get(0).familyName).isEqualTo("Windows Family");
  }

  @Test
  public void macintoshName_isDecodedAsLatin1() throws IOException {
    File file =
        writeFont(
            "mac.ttf",
            createFont(name(PLATFORM_MACINTOSH, 0, 0, NAME_ID_FAMILY, "Caf\u00e9 Sans")));

    assertThat(LibassFontFile.listFaces(file).get(0).familyName).isEqualTo("Caf\u00e9 Sans");
  }

  @Test
  public void openTypeCffVersion_isSupported() throws IOException {
    File file =
        writeFont(
            "cff.otf",
            createFont(SFNT_VERSION_CFF, windowsName(NAME_ID_FAMILY, "CFF Family")));

    assertThat(LibassFontFile.listFaces(file).get(0).familyName).isEqualTo("CFF Family");
  }

  @Test
  public void appleTrueTypeVersion_isSupported() throws IOException {
    File file =
        writeFont(
            "apple.ttf",
            createFont(SFNT_VERSION_APPLE_TRUE_TYPE, windowsName(NAME_ID_FAMILY, "Apple Family")));

    assertThat(LibassFontFile.listFaces(file).get(0).familyName).isEqualTo("Apple Family");
  }

  @Test
  public void getFamilyName_returnsFirstFaceOfCollection() throws IOException {
    byte[] first = createFont(windowsName(NAME_ID_FAMILY, "First Family"));
    byte[] second = createFont(windowsName(NAME_ID_FAMILY, "Second Family"));
    File file = writeFont("first.ttc", createCollection(first, second));

    assertThat(LibassFontFile.getFamilyName(file)).isEqualTo("First Family");
  }

  @Test
  public void unsupportedFile_returnsEmptyList() throws IOException {
    byte[] notAFont = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};
    File file = writeFont("image.ttf", notAFont);

    assertThat(LibassFontFile.listFaces(file)).isEmpty();
    assertThat(LibassFontFile.getFamilyName(file)).isNull();
  }

  @Test
  public void fileSmallerThanHeader_throwsIOException() throws IOException {
    File file = writeFont("tiny.ttf", new byte[] {0, 1, 0, 0});

    assertThrows(IOException.class, () -> LibassFontFile.listFaces(file));
  }

  @Test
  public void truncatedCollectionHeader_throwsIOException() throws IOException {
    byte[] bytes = new byte[SFNT_HEADER_BYTES + 4];
    ByteBuffer buffer = ByteBuffer.wrap(bytes);
    buffer.putInt(TAG_TTCF);
    buffer.putShort((short) 1);
    buffer.putShort((short) 0);
    buffer.putInt(4); // Declares four faces but carries a single offset.
    buffer.putInt(SFNT_HEADER_BYTES + 4);
    File file = writeFont("truncated.ttc", bytes);

    assertThrows(IOException.class, () -> LibassFontFile.listFaces(file));
  }

  @Test
  public void collectionWithTooManyFaces_throwsIOException() throws IOException {
    byte[] bytes = new byte[SFNT_HEADER_BYTES];
    ByteBuffer buffer = ByteBuffer.wrap(bytes);
    buffer.putInt(TAG_TTCF);
    buffer.putShort((short) 1);
    buffer.putShort((short) 0);
    buffer.putInt(100_000);
    File file = writeFont("huge.ttc", bytes);

    assertThrows(IOException.class, () -> LibassFontFile.listFaces(file));
  }

  @Test
  public void collectionWithoutFaces_returnsEmptyList() throws IOException {
    byte[] bytes = new byte[SFNT_HEADER_BYTES];
    ByteBuffer buffer = ByteBuffer.wrap(bytes);
    buffer.putInt(TAG_TTCF);
    buffer.putShort((short) 1);
    buffer.putShort((short) 0);
    buffer.putInt(0);
    File file = writeFont("empty.ttc", bytes);

    assertThat(LibassFontFile.listFaces(file)).isEmpty();
  }

  @Test
  public void faceWithUnreadableDirectory_isSkipped() throws IOException {
    byte[] first = createFont(windowsName(NAME_ID_FAMILY, "Readable"));
    byte[] second = createFont(windowsName(NAME_ID_FAMILY, "Unreadable"));
    byte[] collection = createCollection(first, second);
    // Move the second directory offset past the end of the file.
    ByteBuffer buffer = ByteBuffer.wrap(collection);
    buffer.putInt(SFNT_HEADER_BYTES + 4, 0x7FFFFFFF);

    List<Face> faces = LibassFontFile.listFaces(writeFont("broken.ttc", collection));

    assertThat(faces).hasSize(1);
    assertThat(faces.get(0).index).isEqualTo(0);
    assertThat(faces.get(0).familyName).isEqualTo("Readable");
  }

  @Test
  public void faceWithoutTables_isSkipped() throws IOException {
    byte[] first = createFont(windowsName(NAME_ID_FAMILY, "Readable"));
    byte[] empty = new byte[SFNT_HEADER_BYTES];
    ByteBuffer.wrap(empty).putInt(SFNT_VERSION_TRUE_TYPE);

    List<Face> faces =
        LibassFontFile.listFaces(writeFont("no-tables.ttc", createCollection(first, empty)));

    assertThat(faces).hasSize(1);
    assertThat(faces.get(0).familyName).isEqualTo("Readable");
  }

  @Test
  public void faceWithoutNameTable_isSkipped() throws IOException {
    byte[] font = createFont(windowsName(NAME_ID_FAMILY, "Ignored"));
    byte[] withoutNameTable = createFontWithoutTables(SFNT_VERSION_TRUE_TYPE);

    List<Face> faces =
        LibassFontFile.listFaces(writeFont("no-name.ttc", createCollection(font, withoutNameTable)));

    assertThat(faces).hasSize(1);
    assertThat(faces.get(0).familyName).isEqualTo("Ignored");
  }

  @Test
  public void nameTableOffsetBeyondFile_isSkipped() throws IOException {
    byte[] font = createFont(windowsName(NAME_ID_FAMILY, "Out Of Range"));
    // Point the name table record past the end of the file.
    ByteBuffer buffer = ByteBuffer.wrap(font);
    buffer.putInt(SFNT_HEADER_BYTES + 8, 0x7FFFFFFF);

    assertThat(LibassFontFile.listFaces(writeFont("bad-name.ttf", font))).isEmpty();
  }

  @Test
  public void numberOfTablesBeyondFile_isSkipped() throws IOException {
    byte[] font = createFont(windowsName(NAME_ID_FAMILY, "Too Many"));
    ByteBuffer.wrap(font).putShort(4, (short) 4096);

    assertThat(LibassFontFile.listFaces(writeFont("too-many.ttf", font))).isEmpty();
  }

  @Test
  public void faceWithoutFamilyName_isSkipped() throws IOException {
    byte[] onlyStyle = createFont(windowsName(NAME_ID_SUBFAMILY, "Regular"));

    assertThat(LibassFontFile.listFaces(writeFont("style-only.ttf", onlyStyle))).isEmpty();
  }

  @Test
  public void returnedFaceList_isUnmodifiable() throws IOException {
    File file = writeFont("single.ttf", createFont(windowsName(NAME_ID_FAMILY, "Family")));
    List<Face> faces = LibassFontFile.listFaces(file);

    assertThrows(UnsupportedOperationException.class, () -> faces.add(null));
  }

  // Font fixtures.

  private static Name name(int platformId, int encodingId, int languageId, int nameId, String value) {
    return new Name(platformId, encodingId, languageId, nameId, value);
  }

  private static Name windowsName(int nameId, String value) {
    return name(PLATFORM_WINDOWS, 1, LANGUAGE_ENGLISH, nameId, value);
  }

  private static byte[] createFont(Name... names) {
    return createFont(SFNT_VERSION_TRUE_TYPE, names);
  }

  private static byte[] createFont(int version, Name... names) {
    return createFont(version, createNameTable(names));
  }

  private static byte[] createFont(int version, byte[] nameTable) {
    byte[] bytes = new byte[SFNT_HEADER_BYTES + TABLE_RECORD_BYTES + nameTable.length];
    ByteBuffer buffer = ByteBuffer.wrap(bytes);
    buffer.putInt(version);
    buffer.putShort((short) 1); // numTables
    buffer.putShort((short) 16); // searchRange
    buffer.putShort((short) 0); // entrySelector
    buffer.putShort((short) 0); // rangeShift
    buffer.putInt(TAG_NAME);
    buffer.putInt(0); // checksum
    buffer.putInt(SFNT_HEADER_BYTES + TABLE_RECORD_BYTES);
    buffer.putInt(nameTable.length);
    System.arraycopy(nameTable, 0, bytes, SFNT_HEADER_BYTES + TABLE_RECORD_BYTES, nameTable.length);
    return bytes;
  }

  private static byte[] createFontWithoutTables(int version) {
    return ByteBuffer.allocate(SFNT_HEADER_BYTES).putInt(version).array();
  }

  private static byte[] createNameTable(Name[] names) {
    List<Name> sorted = new ArrayList<>(Arrays.asList(names));
    sorted.sort(
        Comparator.comparingInt((Name name) -> name.platformId)
            .thenComparingInt(name -> name.encodingId)
            .thenComparingInt(name -> name.languageId)
            .thenComparingInt(name -> name.nameId));
    ByteArrayOutputStream strings = new ByteArrayOutputStream();
    int[] offsets = new int[sorted.size()];
    int[] lengths = new int[sorted.size()];
    for (int i = 0; i < sorted.size(); i++) {
      byte[] encoded = sorted.get(i).encode();
      offsets[i] = strings.size();
      lengths[i] = encoded.length;
      strings.write(encoded, 0, encoded.length);
    }
    ByteBuffer table =
        ByteBuffer.allocate(
            NAME_HEADER_BYTES + NAME_RECORD_BYTES * sorted.size() + strings.size());
    table.putShort((short) 0); // format
    table.putShort((short) sorted.size());
    table.putShort((short) (NAME_HEADER_BYTES + NAME_RECORD_BYTES * sorted.size()));
    for (int i = 0; i < sorted.size(); i++) {
      Name name = sorted.get(i);
      table.putShort((short) name.platformId);
      table.putShort((short) name.encodingId);
      table.putShort((short) name.languageId);
      table.putShort((short) name.nameId);
      table.putShort((short) lengths[i]);
      table.putShort((short) offsets[i]);
    }
    table.put(strings.toByteArray());
    return table.array();
  }

  private static byte[] createCollection(byte[]... fonts) {
    int offsetsEnd = SFNT_HEADER_BYTES + 4 * fonts.length;
    List<byte[]> padded = new ArrayList<>();
    int[] offsets = new int[fonts.length];
    int position = offsetsEnd;
    for (int i = 0; i < fonts.length; i++) {
      // Table offsets are relative to the start of the file, not to the face, so relocate them.
      byte[] paddedFont = relocateTables(Arrays.copyOf(fonts[i], align4(fonts[i].length)), position);
      offsets[i] = position;
      position += paddedFont.length;
      padded.add(paddedFont);
    }
    ByteBuffer collection = ByteBuffer.allocate(position);
    collection.putInt(TAG_TTCF);
    collection.putShort((short) 1); // majorVersion
    collection.putShort((short) 0); // minorVersion
    collection.putInt(fonts.length);
    for (int offset : offsets) {
      collection.putInt(offset);
    }
    for (byte[] font : padded) {
      collection.put(font);
    }
    return collection.array();
  }

  private static byte[] relocateTables(byte[] font, int base) {
    ByteBuffer buffer = ByteBuffer.wrap(font);
    int numTables = buffer.getShort(4) & 0xFFFF;
    for (int i = 0; i < numTables; i++) {
      int record = SFNT_HEADER_BYTES + i * TABLE_RECORD_BYTES;
      if (record + TABLE_RECORD_BYTES > font.length) {
        break;
      }
      long offset = buffer.getInt(record + 8) & 0xFFFFFFFFL;
      if (offset + base <= Integer.MAX_VALUE) {
        buffer.putInt(record + 8, (int) (offset + base));
      }
    }
    return font;
  }

  private static int align4(int value) {
    return (value + 3) & ~3;
  }

  private File writeFont(String fileName, byte[] bytes) throws IOException {
    File file = temporaryFolder.newFile(fileName);
    try (OutputStream output = Files.newOutputStream(file.toPath())) {
      output.write(bytes);
    }
    return file;
  }

  private static final class Name {

    private final int platformId;
    private final int encodingId;
    private final int languageId;
    private final int nameId;
    private final String value;

    private Name(int platformId, int encodingId, int languageId, int nameId, String value) {
      this.platformId = platformId;
      this.encodingId = encodingId;
      this.languageId = languageId;
      this.nameId = nameId;
      this.value = value;
    }

    private byte[] encode() {
      return platformId == PLATFORM_MACINTOSH
          ? value.getBytes(StandardCharsets.ISO_8859_1)
          : value.getBytes(StandardCharsets.UTF_16BE);
    }
  }
}
