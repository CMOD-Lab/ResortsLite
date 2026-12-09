package com.demo.resortslite;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ReportServiceTest {

    private ReportService reportService;

    @BeforeEach
    void setUp() {
        reportService = new ReportService();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // generateMonthlyReport tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void generateMonthlyReport_withValidMonthAndYear_returnsNonNullMap() {
        // Act
        Map<String, Object> result = reportService.generateMonthlyReport("March", "2024");

        // Assert
        assertNotNull(result);
    }

    @Test
    void generateMonthlyReport_returnsStatusKey() {
        // Act
        Map<String, Object> result = reportService.generateMonthlyReport("April", "2024");

        // Assert
        assertTrue(result.containsKey("status"),
                "Result map should contain 'status' key");
    }

    @Test
    void generateMonthlyReport_whenDirectoryNotWritable_returnsErrorOrGenerated() {
        // Act
        Map<String, Object> result = reportService.generateMonthlyReport("January", "2024");

        // Assert — either "generated" (if path writable) or "error" (if not)
        String status = (String) result.get("status");
        assertTrue("generated".equals(status) || "error".equals(status),
                "Status should be 'generated' or 'error', got: " + status);
    }

    @Test
    void generateMonthlyReport_onError_containsMessageKey() {
        // Act
        Map<String, Object> result = reportService.generateMonthlyReport("February", "2024");

        // Assert — if error, message key must be present
        String status = (String) result.get("status");
        if ("error".equals(status)) {
            assertTrue(result.containsKey("message"),
                    "Error result should contain 'message' key");
        }
    }

    @Test
    void generateMonthlyReport_onSuccess_containsPathKey() {
        // Act
        Map<String, Object> result = reportService.generateMonthlyReport("June", "2024");

        // Assert — if generated, path key must be present
        String status = (String) result.get("status");
        if ("generated".equals(status)) {
            assertTrue(result.containsKey("path"),
                    "Generated result should contain 'path' key");
        }
    }

    @Test
    void generateMonthlyReport_onSuccess_pathContainsMonthAndYear() {
        // Act
        Map<String, Object> result = reportService.generateMonthlyReport("July", "2024");

        // Assert
        String status = (String) result.get("status");
        if ("generated".equals(status)) {
            String path = (String) result.get("path");
            assertTrue(path.contains("July") && path.contains("2024"),
                    "Path should contain month and year");
        }
    }

    @Test
    void generateMonthlyReport_containsServerPortKey() {
        // Act
        Map<String, Object> result = reportService.generateMonthlyReport("August", "2024");

        // Assert — serverPort is set on success path
        String status = (String) result.get("status");
        if ("generated".equals(status)) {
            assertTrue(result.containsKey("serverPort"),
                    "Result should contain 'serverPort' key");
            assertEquals(8080, result.get("serverPort"));
        }
    }

    @Test
    void generateMonthlyReport_withEmptyMonth_doesNotThrow() {
        // Act & Assert
        assertDoesNotThrow(() -> reportService.generateMonthlyReport("", "2024"));
    }

    @Test
    void generateMonthlyReport_withEmptyYear_doesNotThrow() {
        // Act & Assert
        assertDoesNotThrow(() -> reportService.generateMonthlyReport("March", ""));
    }

    @Test
    void generateMonthlyReport_withNullMonth_doesNotThrowOrReturnsError() {
        // Act
        Map<String, Object> result = reportService.generateMonthlyReport(null, "2024");

        // Assert — should not propagate unchecked exception to caller
        assertNotNull(result);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // buildReportDownloadUrl tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void buildReportDownloadUrl_withValidName_returnsNonNullUrl() {
        // Act
        String url = reportService.buildReportDownloadUrl("march_report.pdf");

        // Assert
        assertNotNull(url);
    }

    @Test
    void buildReportDownloadUrl_containsReportName() {
        // Act
        String url = reportService.buildReportDownloadUrl("april_report.pdf");

        // Assert
        assertTrue(url.contains("april_report.pdf"),
                "URL should contain the report name");
    }

    @Test
    void buildReportDownloadUrl_startsWithHttp() {
        // Act
        String url = reportService.buildReportDownloadUrl("report.pdf");

        // Assert
        assertTrue(url.startsWith("http"),
                "URL should start with http");
    }

    @Test
    void buildReportDownloadUrl_containsDownloadPath() {
        // Act
        String url = reportService.buildReportDownloadUrl("test.pdf");

        // Assert
        assertTrue(url.contains("/download/"),
                "URL should contain '/download/' path segment");
    }

    @Test
    void buildReportDownloadUrl_withEmptyName_returnsUrlEndingWithSlash() {
        // Act
        String url = reportService.buildReportDownloadUrl("");

        // Assert
        assertNotNull(url);
        assertTrue(url.endsWith("/"),
                "URL with empty name should end with '/'");
    }

    @Test
    void buildReportDownloadUrl_withSpecialCharacters_doesNotThrow() {
        // Act & Assert
        assertDoesNotThrow(() -> reportService.buildReportDownloadUrl("report 2024.pdf"));
    }

    @Test
    void buildReportDownloadUrl_differentNamesProduceDifferentUrls() {
        // Act
        String url1 = reportService.buildReportDownloadUrl("report_a.pdf");
        String url2 = reportService.buildReportDownloadUrl("report_b.pdf");

        // Assert
        assertNotEquals(url1, url2);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // getSystemInfo tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void getSystemInfo_returnsNonNullMap() {
        // Act
        Map<String, Object> info = reportService.getSystemInfo();

        // Assert
        assertNotNull(info);
    }

    @Test
    void getSystemInfo_containsReportPathKey() {
        // Act
        Map<String, Object> info = reportService.getSystemInfo();

        // Assert
        assertTrue(info.containsKey("reportPath"),
                "System info should contain 'reportPath' key");
    }

    @Test
    void getSystemInfo_containsBackupPathKey() {
        // Act
        Map<String, Object> info = reportService.getSystemInfo();

        // Assert
        assertTrue(info.containsKey("backupPath"),
                "System info should contain 'backupPath' key");
    }

    @Test
    void getSystemInfo_containsServerPortKey() {
        // Act
        Map<String, Object> info = reportService.getSystemInfo();

        // Assert
        assertTrue(info.containsKey("serverPort"),
                "System info should contain 'serverPort' key");
        assertEquals(8080, info.get("serverPort"));
    }

    @Test
    void getSystemInfo_containsGeneratedAtKey() {
        // Act
        Map<String, Object> info = reportService.getSystemInfo();

        // Assert
        assertTrue(info.containsKey("generatedAt"),
                "System info should contain 'generatedAt' key");
    }

    @Test
    void getSystemInfo_generatedAtIsNonEmpty() {
        // Act
        Map<String, Object> info = reportService.getSystemInfo();

        // Assert
        String generatedAt = (String) info.get("generatedAt");
        assertNotNull(generatedAt);
        assertFalse(generatedAt.isEmpty(), "generatedAt should not be empty");
    }

    @Test
    void getSystemInfo_generatedAtMatchesTimestampPattern() {
        // Act
        Map<String, Object> info = reportService.getSystemInfo();

        // Assert — pattern: yyyy-MM-dd HH:mm:ss
        String generatedAt = (String) info.get("generatedAt");
        assertTrue(generatedAt.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"),
                "generatedAt should match 'yyyy-MM-dd HH:mm:ss' pattern, got: " + generatedAt);
    }

    @Test
    void getSystemInfo_reportPathIsNotNull() {
        // Act
        Map<String, Object> info = reportService.getSystemInfo();

        // Assert
        assertNotNull(info.get("reportPath"));
    }

    @Test
    void getSystemInfo_backupPathIsNotNull() {
        // Act
        Map<String, Object> info = reportService.getSystemInfo();

        // Assert
        assertNotNull(info.get("backupPath"));
    }

    @Test
    void getSystemInfo_calledTwice_returnsConsistentKeys() {
        // Act
        Map<String, Object> info1 = reportService.getSystemInfo();
        Map<String, Object> info2 = reportService.getSystemInfo();

        // Assert
        assertEquals(info1.keySet(), info2.keySet());
    }
}
