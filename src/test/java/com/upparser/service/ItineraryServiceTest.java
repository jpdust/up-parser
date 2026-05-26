package com.upparser.service;

import com.upparser.dto.ParsedItineraryDto;
import com.upparser.model.HotelAccommodation;
import com.upparser.model.Itinerary;
import com.upparser.model.TripLeg;
import com.upparser.repository.ItineraryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ItineraryServiceTest {

    @Mock
    private ItineraryRepository repository;

    @Mock
    private DocumentParserService parserService;

    private ItineraryService service;

    @BeforeEach
    void setUp() {
        service = new ItineraryService(repository, parserService);
    }

    // -----------------------------------------------------------------------
    // createItinerary
    // -----------------------------------------------------------------------

    @Test
    void createItinerary_persistsAndReturnsItinerary() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain",
                "content".getBytes(StandardCharsets.UTF_8));

        ParsedItineraryDto parsed = buildParsedDto("NYC to London Trip", "2024-06-15T08:00:00");
        when(parserService.parseDocument(any())).thenReturn(parsed);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Itinerary result = service.createItinerary(file, "user@example.com");

        assertThat(result.getId()).isNotBlank();
        assertThat(result.getName()).isEqualTo("NYC to London Trip");
        assertThat(result.getUserEmail()).isEqualTo("user@example.com");
        assertThat(result.getCreatedAt()).isNotNull();
        assertThat(result.getTripLegs()).hasSize(1);

        TripLeg leg = result.getTripLegs().get(0);
        assertThat(leg.getDepartureAirport()).isEqualTo("JFK");
        assertThat(leg.getArrivalAirport()).isEqualTo("LHR");
        assertThat(leg.getDepartureDate()).isEqualTo(LocalDateTime.of(2024, 6, 15, 8, 0, 0));
        assertThat(leg.getHotelAccommodation().getHotelName()).isEqualTo("The Savoy");
    }

    @Test
    void createItinerary_callsRepositorySave() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        when(parserService.parseDocument(any()))
                .thenReturn(buildParsedDto("Trip", "2024-06-15T08:00:00"));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.createItinerary(file, "user@example.com");

        ArgumentCaptor<Itinerary> captor = ArgumentCaptor.forClass(Itinerary.class);
        verify(repository).save(captor.capture());

        Itinerary saved = captor.getValue();
        assertThat(saved.getUserEmail()).isEqualTo("user@example.com");
        assertThat(saved.getId()).isNotBlank();
    }

    @Test
    void createItinerary_nullDepartureDate_parsedAsNull() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        ParsedItineraryDto.ParsedTripLegDto legDto = ParsedItineraryDto.ParsedTripLegDto.builder()
                .departureAirport("JFK")
                .arrivalAirport("LHR")
                .departureDate(null)
                .arrivalDate(null)
                .build();

        ParsedItineraryDto parsed = ParsedItineraryDto.builder()
                .name("Null Date Trip")
                .tripLegs(List.of(legDto))
                .build();

        when(parserService.parseDocument(any())).thenReturn(parsed);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Itinerary result = service.createItinerary(file, "user@example.com");

        assertThat(result.getTripLegs().get(0).getDepartureDate()).isNull();
        assertThat(result.getTripLegs().get(0).getArrivalDate()).isNull();
    }

    @Test
    void createItinerary_dateOnlyString_parsedAsMidnight() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        ParsedItineraryDto.ParsedTripLegDto legDto = ParsedItineraryDto.ParsedTripLegDto.builder()
                .departureAirport("JFK")
                .arrivalAirport("LHR")
                .departureDate("2024-06-15")
                .arrivalDate("2024-06-16")
                .build();

        ParsedItineraryDto parsed = ParsedItineraryDto.builder()
                .name("Date Only Trip")
                .tripLegs(List.of(legDto))
                .build();

        when(parserService.parseDocument(any())).thenReturn(parsed);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Itinerary result = service.createItinerary(file, "user@example.com");

        assertThat(result.getTripLegs().get(0).getDepartureDate())
                .isEqualTo(LocalDateTime.of(2024, 6, 15, 0, 0, 0));
    }

    @Test
    void createItinerary_invalidDateString_parsedAsNull() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        ParsedItineraryDto.ParsedTripLegDto legDto = ParsedItineraryDto.ParsedTripLegDto.builder()
                .departureAirport("JFK")
                .arrivalAirport("LHR")
                .departureDate("not-a-date")
                .arrivalDate("also-invalid")
                .build();

        ParsedItineraryDto parsed = ParsedItineraryDto.builder()
                .name("Bad Date Trip")
                .tripLegs(List.of(legDto))
                .build();

        when(parserService.parseDocument(any())).thenReturn(parsed);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Itinerary result = service.createItinerary(file, "user@example.com");

        assertThat(result.getTripLegs().get(0).getDepartureDate()).isNull();
    }

    @Test
    void createItinerary_handlesNullHotelAccommodation() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        ParsedItineraryDto.ParsedTripLegDto legDto = ParsedItineraryDto.ParsedTripLegDto.builder()
                .departureAirport("JFK")
                .arrivalAirport("CDG")
                .departureDate("2024-07-01T10:00:00")
                .arrivalDate("2024-07-01T22:00:00")
                .hotelAccommodation(null)
                .build();

        ParsedItineraryDto parsed = ParsedItineraryDto.builder()
                .name("Paris Trip")
                .tripLegs(List.of(legDto))
                .build();

        when(parserService.parseDocument(any())).thenReturn(parsed);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Itinerary result = service.createItinerary(file, "user@example.com");

        assertThat(result.getTripLegs().get(0).getHotelAccommodation()).isNull();
    }

    // -----------------------------------------------------------------------
    // getItinerariesByEmail
    // -----------------------------------------------------------------------

    @Test
    void getItinerariesByEmail_returnsSortedDescendingByDepartureDate() {
        LocalDateTime older = LocalDateTime.of(2023, 1, 10, 8, 0);
        LocalDateTime newer = LocalDateTime.of(2024, 6, 15, 8, 0);
        LocalDateTime newest = LocalDateTime.of(2025, 3, 20, 8, 0);

        List<Itinerary> unordered = List.of(
                itineraryWithDeparture("i2", older),
                itineraryWithDeparture("i3", newest),
                itineraryWithDeparture("i1", newer)
        );

        when(repository.findByUserEmail("user@example.com")).thenReturn(unordered);

        List<Itinerary> result = service.getItinerariesByEmail("user@example.com");

        assertThat(result).extracting(Itinerary::getId)
                .containsExactly("i3", "i1", "i2");
    }

    @Test
    void getItinerariesByEmail_emptyList_returnsEmpty() {
        when(repository.findByUserEmail("nobody@example.com")).thenReturn(List.of());

        List<Itinerary> result = service.getItinerariesByEmail("nobody@example.com");

        assertThat(result).isEmpty();
    }

    @Test
    void getItinerariesByEmail_tripLegsWithNullDepartureDates_handledGracefully() {
        TripLeg legWithNullDate = TripLeg.builder()
                .departureAirport("JFK")
                .arrivalAirport("LHR")
                .departureDate(null)
                .build();

        Itinerary itinerary = Itinerary.builder()
                .id("i1").name("Null Date Trip").userEmail("u@e.com")
                .tripLegs(List.of(legWithNullDate))
                .createdAt(LocalDateTime.now())
                .build();

        when(repository.findByUserEmail("u@e.com")).thenReturn(List.of(itinerary));

        List<Itinerary> result = service.getItinerariesByEmail("u@e.com");

        assertThat(result).hasSize(1);
    }

    @Test
    void getItinerariesByEmail_nullTripLegs_handledGracefully() {
        Itinerary noLegs = Itinerary.builder()
                .id("i1").name("Empty").userEmail("u@e.com").tripLegs(null).build();

        when(repository.findByUserEmail("u@e.com")).thenReturn(List.of(noLegs));

        List<Itinerary> result = service.getItinerariesByEmail("u@e.com");

        assertThat(result).hasSize(1);
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private ParsedItineraryDto buildParsedDto(String name, String departureDate) {
        ParsedItineraryDto.ParsedHotelDto hotel = ParsedItineraryDto.ParsedHotelDto.builder()
                .hotelName("The Savoy")
                .hotelAddress("Strand, London WC2R 0EU")
                .hotelPhone("+44 20 7836 4343")
                .build();

        ParsedItineraryDto.ParsedTripLegDto leg = ParsedItineraryDto.ParsedTripLegDto.builder()
                .departureAirport("JFK")
                .arrivalAirport("LHR")
                .departureDate(departureDate)
                .arrivalDate("2024-06-15T20:00:00")
                .hotelAccommodation(hotel)
                .build();

        return ParsedItineraryDto.builder()
                .name(name)
                .tripLegs(List.of(leg))
                .build();
    }

    private Itinerary itineraryWithDeparture(String id, LocalDateTime departure) {
        TripLeg leg = TripLeg.builder()
                .departureAirport("JFK")
                .arrivalAirport("LHR")
                .departureDate(departure)
                .build();

        return Itinerary.builder()
                .id(id)
                .name("Trip " + id)
                .userEmail("user@example.com")
                .tripLegs(List.of(leg))
                .createdAt(LocalDateTime.now())
                .build();
    }
}
