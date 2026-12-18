package com.N8.client.controllers;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.scene.image.Image;

/** Optional fallback for local WebP files on JavaFX installations without a WebP reader. */
final class WebpPreview {
  private static final ExecutorService decoder =
      Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("8xbid-webp").factory());

  private WebpPreview() {}

  static void load(String uri, int width, int height, Consumer<Image> done) {
    decoder.execute(
        () -> {
          Image image = decode(uri, width, height);
          Platform.runLater(() -> done.accept(image));
        });
  }

  private static Image decode(String uri, int width, int height) {
    try {
      File file = new File(URI.create(uri));
      if (!file.isFile() || !file.canRead()) return null;
      // Read only a local file through stdin. No shell, remote URLs or temporary files.
      Process process =
          new ProcessBuilder(
                  "ffmpeg",
                  "-v",
                  "error",
                  "-f",
                  "webp_pipe",
                  "-i",
                  "pipe:0",
                  "-frames:v",
                  "1",
                  "-vf",
                  "scale=" + width + ":" + height + ":force_original_aspect_ratio=decrease",
                  "-f",
                  "image2pipe",
                  "-c:v",
                  "png",
                  "pipe:1")
              .redirectInput(file)
              .redirectError(ProcessBuilder.Redirect.DISCARD)
              .start();
      process
          .onExit()
          .orTimeout(8, TimeUnit.SECONDS)
          .exceptionally(error -> process.destroyForcibly());
      try (var stream = process.getInputStream()) {
        Image image = new Image(stream);
        return image.isError() ? null : image;
      } finally {
        process.destroy();
      }
    } catch (IOException | IllegalArgumentException | SecurityException unavailable) {
      return null;
    }
  }
}
