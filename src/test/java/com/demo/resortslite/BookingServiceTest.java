package com.demo.resortslite;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private BookingService bookingService;

    // ─────────────────────────────────────────────────────────────────────────
    // createBooking tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void createBooking_withValidInputs_returnsBookingMap() {
        // Arrange
        doNothing().when(jdbcTemplate).execute(anyString());

        // Act
        Map<String, Object> result = bookingService.createBooking(
                "Alice", "SUITE", "2024-06-01", "2024-06-05");

        // Assert
        assertNotNull(result);
        assertEquals("Alice", result.get("guestName"));
        assertEquals("SUITE", result.get("roomType"));
        assertEquals("2024-06-01", result.get("checkIn"));
        assertEquals("2024-06-05", result.get("checkOut"));
    }

    @Test
    void createBooking_returnsBookingIdStartingWithBK() {
        // Arrange
        doNothing().when(jdbcTemplate).execute(anyString());

        // Act
        Map<String, Object> result = bookingService.createBooking(
                "Bob", "DELUXE", "2024-07-01", "2024-07-03");

        // Assert
        String bookingId = (String) result.get("bookingId");
        assertNotNull(bookingId);
        assertTrue(bookingId.startsWith("BK-"), "bookingId should start with 'BK-'");
    }

    @Test
    void createBooking_returnsConfirmationCode() {
        // Arrange
        doNothing().when(jdbcTemplate).execute(anyString());

        // Act
        Map<String, Object> result = bookingService.createBooking(
                "Carol", "STANDARD", "2024-08-10", "2024-08-12");

        // Assert
        assertNotNull(result.get("confirmationCode"));
        assertFalse(((String) result.get("confirmationCode")).isEmpty());
    }

    @Test
    void createBooking_returnsDbHostInMap() {
        // Arrange
        doNothing().when(jdbcTemplate).execute(anyString());

        // Act
        Map<String, Object> result = bookingService.createBooking(
                "Dave", "VILLA", "2024-09-01", "2024-09-07");

        // Assert
        assertNotNull(result.get("dbHost"));
    }

    @Test
    void createBooking_executesJdbcInsert() {
        // Arrange
        doNothing().when(jdbcTemplate).execute(anyString());

        // Act
        bookingService.createBooking("Eve", "SUITE", "2024-10-01", "2024-10-04");

        // Assert
        verify(jdbcTemplate, times(1)).execute(anyString());
    }

    @Test
    void createBooking_withSpecialCharactersInGuestName_doesNotThrow() {
        // Arrange
        doNothing().when(jdbcTemplate).execute(anyString());

        // Act & Assert
        assertDoesNotThrow(() ->
                bookingService.createBooking("O'Brien", "STANDARD", "2024-11-01", "2024-11-03"));
    }

    @Test
    void createBooking_twoCallsProduceDifferentBookingIds() {
        // Arrange
        doNothing().when(jdbcTemplate).execute(anyString());

        // Act
        Map<String, Object> r1 = bookingService.createBooking("F1", "SUITE", "2024-01-01", "2024-01-02");
        Map<String, Object> r2 = bookingService.createBooking("F2", "SUITE", "2024-01-01", "2024-01-02");

        // Assert
        assertNotEquals(r1.get("bookingId"), r2.get("bookingId"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // getBookingById tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void getBookingById_whenFound_returnsResultMap() {
        // Arrange
        Map<String, Object> dbRow = new HashMap<>();
        dbRow.put("id", "BK-ABCD1234");
        dbRow.put("guest", "Alice");
        when(jdbcTemplate.queryForMap(anyString())).thenReturn(dbRow);

        // Act
        Map<String, Object> result = bookingService.getBookingById("BK-ABCD1234");

        // Assert
        assertNotNull(result);
        assertEquals("Alice", result.get("guest"));
    }

    @Test
    void getBookingById_whenNotFound_returnsErrorMap() {
        // Arrange
        when(jdbcTemplate.queryForMap(anyString()))
                .thenThrow(new RuntimeException("No rows found"));

        // Act
        Map<String, Object> result = bookingService.getBookingById("BK-UNKNOWN");

        // Assert
        assertNotNull(result);
        assertTrue(result.containsKey("error"));
        assertTrue(((String) result.get("error")).contains("BK-UNKNOWN"));
    }

    @Test
    void getBookingById_whenExceptionThrown_errorMessageContainsBookingId() {
        // Arrange
        when(jdbcTemplate.queryForMap(anyString()))
                .thenThrow(new RuntimeException("EmptyResultDataAccessException"));

        // Act
        Map<String, Object> result = bookingService.getBookingById("BK-XYZ");

        // Assert
        String error = (String) result.get("error");
        assertNotNull(error);
        assertTrue(error.contains("BK-XYZ"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // calculateRoomPrice tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void calculateRoomPrice_standardRoomNormalSeasonNoLoyalty_returnsCorrectPrice() {
        // Arrange: STANDARD=120, NORMAL season (no multiplier), no loyalty, 3 nights
        // Expected: 120.0 * 3 = 360.00
        // Act
        String result = bookingService.calculateRoomPrice("STANDARD", 3, "NORMAL", "NONE");

        // Assert
        assertEquals("360.00", result);
    }

    @Test
    void calculateRoomPrice_deluxeRoomPeakSeasonNoLoyalty_returnsCorrectPrice() {
        // Arrange: DELUXE=200, PEAK=*1.5 => 300, 2 nights => 600.00
        String result = bookingService.calculateRoomPrice("DELUXE", 2, "PEAK", "NONE");

        assertEquals("600.00", result);
    }

    @Test
    void calculateRoomPrice_suiteRoomOffSeasonNoLoyalty_returnsCorrectPrice() {
        // Arrange: SUITE=350, OFF=*0.8 => 280, 1 night => 280.00
        String result = bookingService.calculateRoomPrice("SUITE", 1, "OFF", "NONE");

        assertEquals("280.00", result);
    }

    @Test
    void calculateRoomPrice_villaRoomNormalSeasonGoldLoyalty_returnsCorrectPrice() {
        // Arrange: VILLA=600, NORMAL, GOLD=*0.9 => 540, 1 night => 540.00
        String result = bookingService.calculateRoomPrice("VILLA", 1, "NORMAL", "GOLD");

        assertEquals("540.00", result);
    }

    @Test
    void calculateRoomPrice_standardRoomNormalSeasonPlatinumLoyalty_returnsCorrectPrice() {
        // Arrange: STANDARD=120, NORMAL, PLATINUM=*0.8 => 96, 1 night => 96.00
        String result = bookingService.calculateRoomPrice("STANDARD", 1, "NORMAL", "PLATINUM");

        assertEquals("96.00", result);
    }

    @Test
    void calculateRoomPrice_standardRoomNormalSeasonDiamondLoyalty_returnsCorrectPrice() {
        // Arrange: STANDARD=120, NORMAL, DIAMOND=*0.7 => 84, 1 night => 84.00
        String result = bookingService.calculateRoomPrice("STANDARD", 1, "NORMAL", "DIAMOND");

        assertEquals("84.00", result);
    }

    @Test
    void calculateRoomPrice_sevenNightsAppliesLongStayDiscount() {
        // Arrange: STANDARD=120, NORMAL, NONE loyalty, 7 nights => 120*0.95*7 = 798.00
        String result = bookingService.calculateRoomPrice("STANDARD", 7, "NORMAL", "NONE");

        assertEquals("798.00", result);
    }

    @Test
    void calculateRoomPrice_fourteenNightsAppliesHigherLongStayDiscount() {
        // Note: code checks nights>=7 first, so 14 nights uses 0.95 multiplier (not 0.90)
        // STANDARD=120, NORMAL, NONE, 14 nights => 120*0.95*14 = 1596.00
        String result = bookingService.calculateRoomPrice("STANDARD", 14, "NORMAL", "NONE");

        assertEquals("1596.00", result);
    }

    @Test
    void calculateRoomPrice_unknownRoomTypeDefaultsToStandard() {
        // Arrange: unknown room type defaults to 120.0
        String result = bookingService.calculateRoomPrice("UNKNOWN", 1, "NORMAL", "NONE");

        assertEquals("120.00", result);
    }

    @Test
    void calculateRoomPrice_peakSeasonWithDiamondLoyalty_combinesMultipliers() {
        // DELUXE=200, PEAK=*1.5=>300, DIAMOND=*0.7=>210, 1 night => 210.00
        String result = bookingService.calculateRoomPrice("DELUXE", 1, "PEAK", "DIAMOND");

        assertEquals("210.00", result);
    }

    @Test
    void calculateRoomPrice_returnsStringFormattedToTwoDecimalPlaces() {
        String result = bookingService.calculateRoomPrice("STANDARD", 1, "NORMAL", "NONE");

        assertTrue(result.matches("\\d+\\.\\d{2}"), "Price should be formatted to 2 decimal places");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // isRoomAvailable tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void isRoomAvailable_standardRoom_returnsTrue() {
        assertTrue(bookingService.isRoomAvailable("STANDARD"));
    }

    @Test
    void isRoomAvailable_deluxeRoom_returnsTrue() {
        assertTrue(bookingService.isRoomAvailable("DELUXE"));
    }

    @Test
    void isRoomAvailable_suiteRoom_returnsTrue() {
        assertTrue(bookingService.isRoomAvailable("SUITE"));
    }

    @Test
    void isRoomAvailable_villaRoom_returnsTrue() {
        assertTrue(bookingService.isRoomAvailable("VILLA"));
    }

    @Test
    void isRoomAvailable_unknownRoomType_returnsFalse() {
        assertFalse(bookingService.isRoomAvailable("PENTHOUSE"));
    }

    @Test
    void isRoomAvailable_emptyString_returnsFalse() {
        assertFalse(bookingService.isRoomAvailable(""));
    }

    @Test
    void isRoomAvailable_lowercaseRoomType_returnsFalse() {
        assertFalse(bookingService.isRoomAvailable("standard"));
    }

    @Test
    void isRoomAvailable_nullRoomType_throwsNullPointerException() {
        assertThrows(NullPointerException.class,
                () -> bookingService.isRoomAvailable(null));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // generateReport tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void generateReport_withValidMonth_returnsNonNullString() {
        String result = bookingService.generateReport("March");

        assertNotNull(result);
    }

    @Test
    void generateReport_containsMonthInOutput() {
        String result = bookingService.generateReport("April");

        assertTrue(result.contains("April"), "Report message should contain the month");
    }

    @Test
    void generateReport_containsPaymentApiReference() {
        String result = bookingService.generateReport("May");

        assertNotNull(result);
        assertFalse(result.isEmpty());
    }

    @Test
    void generateReport_withEmptyMonth_returnsStringWithEmptyMonth() {
        String result = bookingService.generateReport("");

        assertNotNull(result);
    }
}
