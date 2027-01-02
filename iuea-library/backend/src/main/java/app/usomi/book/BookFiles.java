package app.usomi.book;

import app.usomi.common.ApiException;
import app.usomi.common.Strings;
import app.usomi.config.WebConfig;
import app.usomi.storage.StorageService;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** EPUB files for the web reader: browsers may not fetch them from other libraries themselves. */
@Component
public class BookFiles {
  private static final Logger log = LoggerFactory.getLogger(BookFiles.class);
  private static final int MAX_BYTES = 60 * 1024 * 1024;
  private static final int KEEP = 400;

  private final BookService books;
  private final StorageService storage;
  private final HttpClient http;
  private final Path dir = Path.of(System.getProperty("java.io.tmpdir"), "usomi-books");
  private final ConcurrentHashMap<String, Object> locks = new ConcurrentHashMap<>();

  public BookFiles(BookService books, StorageService storage, HttpClient http) {
    this.books = books;
    this.storage = storage;
    this.http = http;
  }

  public Path epub(String id) {
    Book book = books.findAnyId(id).filter(b -> b.isActive).orElseThrow(() -> ApiException.notFound("Book not found."));
    if (book.fileKey != null) {
      Path local = storage.localFile(book.fileKey);
      if (local != null) {
        if (!Files.isRegularFile(local)) throw ApiException.notFound("This book's file is missing.");
        return local;
      }
    }
    String url = Strings.str(books.withReadableUrl(book).get("fileUrl"));
    if (url == null || !"epub".equalsIgnoreCase(book.fileFormat)) throw ApiException.notFound("This book can't be read here.");
    URI uri = URI.create(url);
    // Our own uploads, or the libraries we search: never a link someone else could have chosen.
    if (book.fileKey == null && !trusted(uri)) throw ApiException.notFound("This book can't be read here.");

    Path file = dir.resolve(book.id + "-" + Integer.toHexString(uri.getPath().hashCode()) + ".epub");
    synchronized (locks.computeIfAbsent(book.id, k -> new Object())) {
      if (!Files.exists(file)) download(uri, file);
    }
    return file;
  }

  static boolean trusted(URI uri) {
    String host = uri.getHost();
    return "https".equals(uri.getScheme()) && host != null && List.of("gutenberg.org", "standardebooks.org", "archive.org").stream()
        .anyMatch(h -> host.equals(h) || host.endsWith("." + h));
  }

  private void download(URI uri, Path file) {
    Path part = null;
    try {
      Files.createDirectories(dir);
      HttpResponse<InputStream> res = open(uri);
      byte[] bytes;
      try (InputStream in = res.body()) {
        bytes = in.readNBytes(MAX_BYTES + 1);
      }
      // An EPUB is a zip; error pages sometimes arrive with status 200.
      if (res.statusCode() != 200 || bytes.length > MAX_BYTES || bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') {
        throw new IOException("status " + res.statusCode() + ", " + bytes.length + " bytes");
      }
      part = Files.createTempFile(dir, "part", null);
      Files.write(part, bytes);
      Files.move(part, file, StandardCopyOption.ATOMIC_MOVE);
      trim();
    } catch (IOException e) {
      log.warn("Could not fetch {}: {}", uri, e.toString());
      throw new ApiException(HttpStatus.BAD_GATEWAY, "The library that holds this book isn't answering. Try again in a minute.");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Try again in a minute.");
    }
  }

  /** Slow lines often fail to connect once and work the next time. */
  private HttpResponse<InputStream> open(URI uri) throws IOException, InterruptedException {
    HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).header("User-Agent", WebConfig.USER_AGENT).build();
    for (int attempt = 1; ; attempt++) {
      try {
        return http.send(req, HttpResponse.BodyHandlers.ofInputStream());
      } catch (HttpConnectTimeoutException | ConnectException e) {
        if (attempt == 3) throw e;
      }
    }
  }

  private void trim() throws IOException {
    try (var files = Files.list(dir)) {
      for (Path old : files.filter(p -> p.toString().endsWith(".epub"))
          .sorted(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed()).skip(KEEP).toList()) {
        Files.deleteIfExists(old);
      }
    }
  }
}
