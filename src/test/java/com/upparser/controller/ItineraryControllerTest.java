package com.upparser.controller;

import com.upparser.exception.DocumentParsingException;
import com.upparser.model.HotelAccommodation;
import com.upparser.model.Itinerary;
import com.upparser.model.TripLeg;
import com.upparser.service.ItineraryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ItineraryController.class)
class ItineraryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ItineraryService itineraryService;

    // -----------------------------------------------------------------------
    // POST /api/itineraries
    // -----------------------------------------------------------------------

    @Test
    void createItinerary_returns201WithCreatedItinerary() throws Exception {
        Itinerary created = buildItinerary("abc-123", "London Trip", "user@example.com");
        when(itineraryService.createItinerary(any(), eq("user@example.com"))).thenReturn(created);

        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "Flight JFK-LHR".getBytes());

        mockMvc.perform(multipart("/api/itineraries")
                        .file(file)
                        .param("email", "user@example.com"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", is("abc-123")))
                .andExpect(jsonPath("$.name", is("London Trip")))
                .andExpect(jsonPath("$.userEmail", is("user@example.com")))
                .andExpect(jsonPath("$.tripLegs", hasSize(1)))
                .andExpect(jsonPath("$.tripLegs[0].departureAirport", is("JFK")))
                .andExpect(jsonPath("$.tripLegs[0].arrivalAirport", is("LHR")));
    }

    @Test
    void createItinerary_missingEmailParam_returns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        mockMvc.perform(multipart("/api/itineraries").file(file))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createItinerary_missingFilePart_returns400() throws Exception {
        mockMvc.perform(multipart("/api/itineraries")
                        .param("email", "user@example.com"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createItinerary_serviceThrowsDocumentParsingException_returns400() throws Exception {
        when(itineraryService.createItinerary(any(), any()))
                .thenThrow(new DocumentParsingException("Unsupported file type: xyz"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.xyz", "application/octet-stream", "data".getBytes());

        mockMvc.perform(multipart("/api/itineraries")
                        .file(file)
                        .param("email", "user@example.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("Unsupported file type: xyz")));
    }

    // -----------------------------------------------------------------------
    // GET /api/itineraries
    // -----------------------------------------------------------------------

    @Test
    void getItineraries_returnsListInOrder() throws Exception {
        List<Itinerary> itineraries = List.of(
                buildItinerary("i1", "Trip 1", "user@example.com"),
                buildItinerary("i2", "Trip 2", "user@example.com")
        );
        when(itineraryService.getItinerariesByEmail("user@example.com")).thenReturn(itineraries);

        mockMvc.perform(get("/api/itineraries")
                        .param("email", "user@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is("i1")))
                .andExpect(jsonPath("$[1].id", is("i2")));
    }

    @Test
    void getItineraries_emptyResult_returnsEmptyArray() throws Exception {
        when(itineraryService.getItinerariesByEmail("nobody@example.com")).thenReturn(List.of());

        mockMvc.perform(get("/api/itineraries")
                        .param("email", "nobody@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void getItineraries_missingEmailParam_returns400() throws Exception {
        mockMvc.perform(get("/api/itineraries"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createItinerary_maxUploadSizeExceeded_returns413() throws Exception {
        when(itineraryService.createItinerary(any(), any()))
                .thenThrow(new MaxUploadSizeExceededException(1L));

        MockMultipartFile file = new MockMultipartFile(
                "file", "big.txt", "text/plain", "content".getBytes());

        mockMvc.perform(multipart("/api/itineraries")
                        .file(file)
                        .param("email", "user@example.com"))
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void createItinerary_unexpectedException_returns500() throws Exception {
        when(itineraryService.createItinerary(any(), any()))
                .thenThrow(new RuntimeException("Unexpected failure"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        mockMvc.perform(multipart("/api/itineraries")
                        .file(file)
                        .param("email", "user@example.com"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error", is("An unexpected error occurred")));
    }

    @Test
    void getItineraries_hotelFieldsSerializedCorrectly() throws Exception {
        Itinerary itinerary = buildItinerary("id-hotel", "Hotel Trip", "hotel@example.com");
        when(itineraryService.getItinerariesByEmail("hotel@example.com"))
                .thenReturn(List.of(itinerary));

        mockMvc.perform(get("/api/itineraries")
                        .param("email", "hotel@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tripLegs[0].hotelAccommodation.hotelName", is("The Savoy")))
                .andExpect(jsonPath("$[0].tripLegs[0].hotelAccommodation.hotelAddress",
                        is("Strand, London")))
                .andExpect(jsonPath("$[0].tripLegs[0].hotelAccommodation.hotelPhone",
                        is("+44 20 7836 4343")));
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private Itinerary buildItinerary(String id, String name, String userEmail) {
        TripLeg leg = TripLeg.builder()
                .departureAirport("JFK")
                .arrivalAirport("LHR")
                .departureDate(LocalDateTime.of(2024, 6, 15, 8, 0))
                .arrivalDate(LocalDateTime.of(2024, 6, 15, 20, 0))
                .hotelAccommodation(HotelAccommodation.builder()
                        .hotelName("The Savoy")
                        .hotelAddress("Strand, London")
                        .hotelPhone("+44 20 7836 4343")
                        .build())
                .build();

        return Itinerary.builder()
                .id(id)
                .name(name)
                .userEmail(userEmail)
                .tripLegs(List.of(leg))
                .createdAt(LocalDateTime.of(2024, 6, 14, 10, 0))
                .build();
    }
}
