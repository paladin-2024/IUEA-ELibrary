package app.usomi.storage;

import app.usomi.config.AppProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** Cloudflare R2 (S3 API) with a local-disk fallback for development, like r2.service.js. */
@Service
public class StorageService {
  private static final Logger log = LoggerFactory.getLogger(StorageService.class);

  private final AppProperties props;
  private final AppProperties.R2 r2;
  private S3Client s3;
  private S3Presigner presigner;

  public StorageService(AppProperties props) {
    this.props = props;
    this.r2 = props.r2();
    if (r2.configured()) {
      URI endpoint = URI.create("https://" + r2.accountId() + ".r2.cloudflarestorage.com");
      var creds = StaticCredentialsProvider.create(AwsBasicCredentials.create(r2.accessKey(), r2.secretKey()));
      var cfg = S3Configuration.builder().pathStyleAccessEnabled(true).build();
      this.s3 = S3Client.builder().region(Region.of("auto")).endpointOverride(endpoint)
          .credentialsProvider(creds).serviceConfiguration(cfg).build();
      this.presigner = S3Presigner.builder().region(Region.of("auto")).endpointOverride(endpoint)
          .credentialsProvider(creds).serviceConfiguration(cfg).build();
    } else {
      log.info("R2 not configured; storing uploads under {}", props.uploadsDir());
    }
  }

  public boolean r2Configured() {
    return s3 != null;
  }

  /** Uploads and returns the public URL. */
  public String upload(byte[] bytes, String key, String contentType) {
    if (s3 == null) return saveLocally(bytes, key);
    s3.putObject(b -> b.bucket(r2.bucket()).key(key).contentType(contentType), RequestBody.fromBytes(bytes));
    return trimSlash(r2.publicUrl()) + "/" + key;
  }

  public String uploadBookFile(MultipartFile file, String bookId) {
    String key = "books/" + bookId + "." + ext(file.getOriginalFilename(), "epub");
    return upload(bytes(file), key, file.getContentType());
  }

  public String uploadCover(byte[] bytes, String bookId) {
    return upload(bytes, "covers/" + bookId + ".jpg", "image/jpeg");
  }

  public String uploadAvatar(MultipartFile file, String userId) {
    String key = "avatars/" + userId + "." + ext(file.getOriginalFilename(), "jpg");
    return upload(bytes(file), key, file.getContentType());
  }

  public String signedUrl(String key) {
    if (s3 == null) return trimSlash(props.serverUrl()) + "/uploads/" + key;
    if (r2.publicUrl() != null && !r2.publicUrl().isBlank()) return trimSlash(r2.publicUrl()) + "/" + key;
    return presigner.presignGetObject(p -> p.signatureDuration(Duration.ofHours(1))
        .getObjectRequest(g -> g.bucket(r2.bucket()).key(key))).url().toString();
  }

  public void delete(String key) {
    if (s3 == null) {
      try {
        Files.deleteIfExists(Path.of(props.uploadsDir(), key));
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
      return;
    }
    s3.deleteObject(b -> b.bucket(r2.bucket()).key(key));
  }

  public static String ext(String filename, String fallback) {
    if (filename == null || !filename.contains(".")) return fallback;
    return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
  }

  private String saveLocally(byte[] bytes, String key) {
    try {
      Path dest = Path.of(props.uploadsDir(), key).normalize();
      if (!dest.startsWith(Path.of(props.uploadsDir()).normalize())) throw new IllegalArgumentException("Bad key");
      Files.createDirectories(dest.getParent());
      Files.write(dest, bytes);
      return trimSlash(props.serverUrl()) + "/uploads/" + key;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static byte[] bytes(MultipartFile f) {
    try {
      return f.getBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static String trimSlash(String s) {
    return s == null ? "" : s.replaceAll("/+$", "");
  }
}
