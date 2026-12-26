package org.triplea.services.latest.version;

import java.io.StringWriter;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import lombok.AllArgsConstructor;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import org.triplea.http.client.github.LatestReleaseResponse;
import org.triplea.http.client.github.LatestReleaseResponse.Asset;

/// Describes a game release in the `updates.xml` format of install4j, whose updater runs inside the
/// game.
@UtilityClass
class UpdateDescriptor {
  /// install4j reads a descriptor without entries as "no update".
  static final String NO_UPDATE = "<updateDescriptor baseUrl=\"\"/>";

  /// The ids are set in `game-app/game-headed/build.install4j` of the triplea repo and must never
  /// change: an installed game only finds updates listed under the id it was installed from.
  @AllArgsConstructor
  private enum Installer {
    LINUX("36", "_unix.sh"),
    WINDOWS("87", "_windows-64bit.exe"),
    MAC("557", "_macos.dmg");

    private final String mediaFileId;
    private final String fileNameSuffix;
  }

  /// Empty unless the release has every installer with its digest. A release is visible on GitHub
  /// shortly before its installers are uploaded.
  @SneakyThrows(XMLStreamException.class)
  static Optional<String> toXml(LatestReleaseResponse release) {
    Map<Installer, Asset> assets = new EnumMap<>(Installer.class);
    for (Installer installer : Installer.values()) {
      release.getAssets().stream()
          .filter(asset -> asset.getName().endsWith(installer.fileNameSuffix))
          .filter(asset -> asset.getSha256().isPresent())
          .findAny()
          .ifPresent(asset -> assets.put(installer, asset));
    }
    if (assets.size() < Installer.values().length) {
      return Optional.empty();
    }

    String anyUrl = assets.get(Installer.LINUX).getDownloadUrl();
    StringWriter xml = new StringWriter();
    XMLStreamWriter writer = XMLOutputFactory.newInstance().createXMLStreamWriter(xml);
    writer.writeStartElement("updateDescriptor");
    writer.writeAttribute("baseUrl", anyUrl.substring(0, anyUrl.lastIndexOf('/') + 1));
    for (Map.Entry<Installer, Asset> entry : assets.entrySet()) {
      Asset asset = entry.getValue();
      writer.writeEmptyElement("entry");
      writer.writeAttribute("targetMediaFileId", entry.getKey().mediaFileId);
      writer.writeAttribute("newVersion", release.getTagName());
      writer.writeAttribute("fileName", asset.getName());
      writer.writeAttribute("fileSize", String.valueOf(asset.getSize()));
      writer.writeAttribute("sha256Sum", asset.getSha256().orElseThrow());
      if (entry.getKey() == Installer.MAC) {
        writer.writeAttribute("archive", "true");
        writer.writeAttribute("singleBundle", "true");
      }
    }
    writer.writeEndElement();
    writer.flush();
    return Optional.of(xml.toString());
  }
}
