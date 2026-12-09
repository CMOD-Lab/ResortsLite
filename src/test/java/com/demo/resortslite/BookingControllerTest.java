package com.demo.resortslite;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingControllerTest {

    @Mock
    private BookingService bookingService;

    @InjectMocks
    private BookingController bookingController;

    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        session = new MockHttpSession();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // createBooking tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void createBooking_withValidParams_returnsConfirmedStatus() {
        // Arrange
        Map<String, Object> mockBooking = new HashMap<>();
        mockBooking.put("bookingId", "BK-ABCD1234");
        mockBooking.put("guestName", "Alice");
        when(bookingService.createBooking(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(mockBooking);

        // Act
        Map<String, Object> response = bookingController.createBooking(
                "Alice", "SUITE", "2024-06-01", "2024-06-05", session);

        // Assert
        assertNotNull(response);
        assertEquals("confirmed", response.get("status"));
    }

    @Test
    void createBooking_responseContainsBookingObject() {
        // Arrange
        Map<String, Object> mockBooking = new HashMap<>();
        mockBooking.put("bookingId", "BK-ABCD1234");
        when(bookingService.createBooking(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(mockBooking);

        // Act
        Map<String, Object> response = bookingController.createBooking(
                "Bob", "DELUXE", "2024-07-01", "2024-07-03", session);

        // Assert
        assertTrue(response.containsKey("booking"), "Response should contain 'booking' key");
        assertNotNull(response.get("booking"));
    }

    @Test
    void createBooking_storesLastBookingInSession() {
        // Arrange
        Map<String, Object> mockBooking = new HashMap<>();
        mockBooking.put("bookingId", "BK-ABCD1234");
        when(bookingService.createBooking(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(mockBooking);

        // Act
        bookingController.createBooking("Carol", "STANDARD", "2024-08-01", "2024-08-03", session);

        // Assert
        assertNotNull(session.getAttribute("lastBooking"),
                "Session should contain 'lastBooking' attribute");
    }

    @Test
    void createBooking_storesGuestNameInSession() {
        // Arrange
        Map<String, Object> mockBooking = new HashMap<>();
        mockBooking.put("bookingId", "BK-ABCD1234");
        when(bookingService.createBooking(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(mockBooking);

        // Act
        bookingController.createBooking("Dave", "VILLA", "2024-09-01", "2024-09-05", session);

        // Assert
        assertEquals("Dave", session.getAttribute("guestName"),
                "Session should store the guest name");
    }

    @Test
    void createBooking_callsBookingServiceCreateBooking() {
        // Arrange
        Map<String, Object> mockBooking = new HashMap<>();
        mockBooking.put("bookingId", "BK-ABCD1234");
        when(bookingService.createBooking("Eve", "SUITE", "2024-10-01", "2024-10-04"))
                .thenReturn(mockBooking);

        // Act
        bookingController.createBooking("Eve", "SUITE", "2024-10-01", "2024-10-04", session);

        // Assert
        verify(bookingService, times(1))
                .createBooking("Eve", "SUITE", "2024-10-01", "2024-10-04");
    }

    @Test
    void createBooking_bookingAddedToCache() {
        // Arrange
        Map<String, Object> mockBooking = new HashMap<>();
        mockBooking.put("bookingId", "BK-CACHE001");
        when(bookingService.createBooking(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(mockBooking);

        // Act
        Map<String, Object> response = bookingController.createBooking(
                "Frank", "SUITE", "2024-11-01", "2024-11-03", session);

        // Assert — booking is returned in response (cache is internal, verify via response)
        assertNotNull(response.get("booking"));
    }

    @Test
    void createBooking_withDifferentRoomTypes_returnsConfirmedForEach() {
        // Arrange
        String[] roomTypes = {"STANDARD", "DELUXE", "SUITE", "VILLA"};
        for (String roomType : roomTypes) {
            Map<String, Object> mockBooking = new HashMap<>();
            mockBooking.put("bookingId", "BK-" + roomType);
            when(bookingService.createBooking(anyString(), eq(roomType), anyString(), anyString()))
                    .thenReturn(mockBooking);

            // Act
            Map<String, Object> response = bookingController.createBooking(
                    "Guest", roomType, "2024-01-01", "2024-01-02", session);

            // Assert
            assertEquals("confirmed", response.get("status"),
                    "Should be confirmed for room type: " + roomType);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // getBookingStatus tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void getBookingStatus_withValidBookingId_returnsResultMap() {
        // Arrange
        Map<String, Object> mockDetails = new HashMap<>();
        mockDetails.put("id", "BK-ABCD1234");
        when(bookingService.getBookingById("BK-ABCD1234")).thenReturn(mockDetails);

        // Act
        Map<String, Object> result = bookingController.getBookingStatus("BK-ABCD1234", session);

        // Assert
        assertNotNull(result);
    }

    @Test
    void getBookingStatus_containsBookingIdInResponse() {
        // Arrange
        Map<String, Object> mockDetails = new HashMap<>();
        when(bookingService.getBookingById("BK-TEST001")).thenReturn(mockDetails);

        // Act
        Map<String, Object> result = bookingController.getBookingStatus("BK-TEST001", session);

        // Assert
        assertEquals("BK-TEST001", result.get("bookingId"));
    }

    @Test
    void getBookingStatus_containsDetailsKey() {
        // Arrange
        Map<String, Object> mockDetails = new HashMap<>();
        mockDetails.put("guest", "Alice");
        when(bookingService.getBookingById(anyString())).thenReturn(mockDetails);

        // Act
        Map<String, Object> result = bookingController.getBookingStatus("BK-ABCD1234", session);

        // Assert
        assertTrue(result.containsKey("details"), "Response should contain 'details' key");
    }

    @Test
    void getBookingStatus_withNoSessionGuest_sessionGuestIsNull() {
        // Arrange
        Map<String, Object> mockDetails = new HashMap<>();
        when(bookingService.getBookingById(anyString())).thenReturn(mockDetails);

        // Act
        Map<String, Object> result = bookingController.getBookingStatus("BK-ABCD1234", session);

        // Assert — no guestName set in session, so sessionGuest should be null
        assertNull(result.get("sessionGuest"),
                "sessionGuest should be null when not set in session");
    }

    @Test
    void getBookingStatus_withSessionGuest_returnsGuestName() {
        // Arrange
        session.setAttribute("guestName", "Alice");
        Map<String, Object> mockDetails = new HashMap<>();
        when(bookingService.getBookingById(anyString())).thenReturn(mockDetails);

        // Act
        Map<String, Object> result = bookingController.getBookingStatus("BK-ABCD1234", session);

        // Assert
        assertEquals("Alice", result.get("sessionGuest"));
    }

    @Test
    void getBookingStatus_callsBookingServiceGetBookingById() {
        // Arrange
        Map<String, Object> mockDetails = new HashMap<>();
        when(bookingService.getBookingById("BK-VERIFY")).thenReturn(mockDetails);

        // Act
        bookingController.getBookingStatus("BK-VERIFY", session);

        // Assert
        verify(bookingService, times(1)).getBookingById("BK-VERIFY");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // checkAvailability tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void checkAvailability_withValidRoomType_returnsNonNullMap() {
        // Arrange
        when(bookingService.isRoomAvailable("SUITE")).thenReturn(true);

        // Act
        Map<String, Object> result = bookingController.checkAvailability("SUITE");

        // Assert
        assertNotNull(result);
    }

    @Test
    void checkAvailability_containsRoomTypeInResponse() {
        // Arrange
        when(bookingService.isRoomAvailable("DELUXE")).thenReturn(true);

        // Act
        Map<String, Object> result = bookingController.checkAvailability("DELUXE");

        // Assert
        assertEquals("DELUXE", result.get("roomType"));
    }

    @Test
    void checkAvailability_containsAvailableKey() {
        // Arrange
        when(bookingService.isRoomAvailable("STANDARD")).thenReturn(true);

        // Act
        Map<String, Object> result = bookingController.checkAvailability("STANDARD");

        // Assert
        assertTrue(result.containsKey("available"), "Response should contain 'available' key");
    }

    @Test
    void checkAvailability_whenRoomAvailable_returnsTrue() {
        // Arrange
        when(bookingService.isRoomAvailable("VILLA")).thenReturn(true);

        // Act
        Map<String, Object> result = bookingController.checkAvailability("VILLA");

        // Assert
        assertEquals(true, result.get("available"));
    }

    @Test
    void checkAvailability_whenRoomNotAvailable_returnsFalse() {
        // Arrange
        when(bookingService.isRoomAvailable("PENTHOUSE")).thenReturn(false);

        // Act
        Map<String, Object> result = bookingController.checkAvailability("PENTHOUSE");

        // Assert
        assertEquals(false, result.get("available"));
    }

    @Test
    void checkAvailability_containsInventoryEndpointKey() {
        // Arrange
        when(bookingService.isRoomAvailable(anyString())).thenReturn(true);

        // Act
        Map<String, Object> result = bookingController.checkAvailability("SUITE");

        // Assert
        assertTrue(result.containsKey("inventoryEndpoint"),
                "Response should contain 'inventoryEndpoint' key");
    }

    @Test
    void checkAvailability_inventoryEndpointContainsExpectedUrl() {
        // Arrange
        when(bookingService.isRoomAvailable(anyString())).thenReturn(true);

        // Act
        Map<String, Object> result = bookingController.checkAvailability("SUITE");

        // Assert
        String endpoint = (String) result.get("inventoryEndpoint");
        assertNotNull(endpoint);
        assertTrue(endpoint.contains("inventory-service"),
                "Inventory endpoint should reference inventory-service");
    }

    @Test
    void checkAvailability_callsBookingServiceIsRoomAvailable() {
        // Arrange
        when(bookingService.isRoomAvailable("STANDARD")).thenReturn(true);

        // Act
        bookingController.checkAvailability("STANDARD");

        // Assert
        verify(bookingService, times(1)).isRoomAvailable("STANDARD");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // downloadReport tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void downloadReport_withValidMonth_returnsNonNullMap() {
        // Arrange
        when(bookingService.generateReport("March")).thenReturn("Report generated for March");

        // Act
        Map<String, Object> result = bookingController.downloadReport("March");

        // Assert
        assertNotNull(result);
    }

    @Test
    void downloadReport_containsReportPathKey() {
        // Arrange
        when(bookingService.generateReport(anyString())).thenReturn("Report generated");

        // Act
        Map<String, Object> result = bookingController.downloadReport("April");

        // Assert
        assertTrue(result.containsKey("reportPath"), "Response should contain 'reportPath' key");
    }

    @Test
    void downloadReport_reportPathContainsMonth() {
        // Arrange
        when(bookingService.generateReport(anyString())).thenReturn("Report generated");

        // Act
        Map<String, Object> result = bookingController.downloadReport("May");

        // Assert
        String reportPath = (String) result.get("reportPath");
        assertNotNull(reportPath);
        assertTrue(reportPath.contains("May"), "Report path should contain the month");
    }

    @Test
    void downloadReport_reportPathContainsPdfExtension() {
        // Arrange
        when(bookingService.generateReport(anyString())).thenReturn("Report generated");

        // Act
        Map<String, Object> result = bookingController.downloadReport("June");

        // Assert
        String reportPath = (String) result.get("reportPath");
        assertTrue(reportPath.endsWith(".pdf"), "Report path should end with .pdf");
    }

    @Test
    void downloadReport_containsMessageKey() {
        // Arrange
        when(bookingService.generateReport("July")).thenReturn("Report for July");

        // Act
        Map<String, Object> result = bookingController.downloadReport("July");

        // Assert
        assertTrue(result.containsKey("message"), "Response should contain 'message' key");
    }

    @Test
    void downloadReport_messageMatchesServiceResponse() {
        // Arrange
        when(bookingService.generateReport("August")).thenReturn("Report for August");

        // Act
        Map<String, Object> result = bookingController.downloadReport("August");

        // Assert
        assertEquals("Report for August", result.get("message"));
    }

    @Test
    void downloadReport_callsBookingServiceGenerateReport() {
        // Arrange
        when(bookingService.generateReport("September")).thenReturn("Report for September");

        // Act
        bookingController.downloadReport("September");

        // Assert
        verify(bookingService, times(1)).generateReport("September");
    }

    @Test
    void downloadReport_reportPathStartsWithLegacyPath() {
        // Arrange
        when(bookingService.generateReport(anyString())).thenReturn("Report generated");

        // Act
        Map<String, Object> result = bookingController.downloadReport("October");

        // Assert
        String reportPath = (String) result.get("reportPath");
        assertTrue(reportPath.startsWith("/var/legacy/reports/"),
                "Report path should start with /var/legacy/reports/");
    }
}
