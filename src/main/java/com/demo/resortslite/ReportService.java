package com.demo.resortslite;

import org.springframework.stereotype.Service;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import javax.annotation.PreDestroy;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@Service
public class ReportService {

    // Reports are now kept in Amazon S3 (bucket from APP_S3_BUCKET) under this key prefix.
    private static final String REPORT_KEY_PREFIX = "reports/";

    private S3Client s3Client; // built lazily on first use

    // Nightly backups are kept under this Amazon S3 key prefix, not on a local drive.
    private static final String BACKUP_KEY_PREFIX = "backups/nightly/";

    // Listen port comes from PORT (default 8080), the same value as server.port in application.properties.
    private static final int SERVER_PORT = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080")); // same as server.port=${PORT:8080}

    public Map<String, Object> generateMonthlyReport(String month, String year) {
        String fileName = "resort_report_" + month + "_" + year + ".csv";
        String fullPath = REPORT_KEY_PREFIX + fileName;

        Map<String, Object> result = new HashMap<>();

        try {
            String content = "BookingID,GuestName,RoomType,CheckIn,CheckOut,Amount\n"
                    + "BK-001,John Smith,SUITE,2024-03-01,2024-03-05,1750.00\n"
                    + "BK-002,Jane Doe,DELUXE,2024-03-03,2024-03-07,960.00\n";

            String bucket = System.getenv("APP_S3_BUCKET");
            if (bucket == null || bucket.isEmpty()) {
                throw new IOException("APP_S3_BUCKET is not set");
            }
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(fullPath)
                    .contentType("text/csv")
                    .build();
            s3().putObject(putRequest, RequestBody.fromString(content));

            result.put("status", "generated");
            result.put("path", fullPath);
            result.put("serverPort", SERVER_PORT); // czr-port-001

        } catch (IOException | SdkException e) {
            result.put("status", "error");
            result.put("message", e.getMessage());
        }

        return result;
    }

    private synchronized S3Client s3() {
        if (s3Client == null) {
            s3Client = S3Client.create();
        }
        return s3Client;
    }

    @PreDestroy
    synchronized void closeS3() {
        if (s3Client != null) {
            s3Client.close();
            s3Client = null;
        }
    }

    // VIOLATION [Code Sustainability / Medium]: No JavaDoc or method documentation.
    // Missing documentation is flagged across all public methods in the codebase.
    // This increases onboarding time and transformation risk for automated tools.
    public String buildReportDownloadUrl(String reportName) { // doc-missing-001
        // VIOLATION cr-java-0088 [Cloud Compatibility / Mandatory]: Plain HTTP URL
        // hardcoded for report download. Cloud security standards enforce HTTPS.
        return "http://reports.resorts-internal.com:8080/download/" + reportName; // cr-java-0088
    }

    public Map<String, Object> getSystemInfo() { // doc-missing-001
        String timestamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
                .withZone(ZoneOffset.UTC).format(Instant.now());
        Map<String, Object> info = new HashMap<>();
        info.put("reportPath", REPORT_KEY_PREFIX);
        info.put("backupPath", BACKUP_KEY_PREFIX);
        info.put("serverPort", SERVER_PORT);        // czr-port-001
        info.put("generatedAt", timestamp);
        return info;
    }
}
