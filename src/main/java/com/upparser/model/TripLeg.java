package com.upparser.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

public class TripLeg {

    private String departureAirport;
    private String arrivalAirport;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime departureDate;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime arrivalDate;

    private HotelAccommodation hotelAccommodation;

    public TripLeg() {}

    public TripLeg(String departureAirport, String arrivalAirport,
                   LocalDateTime departureDate, LocalDateTime arrivalDate,
                   HotelAccommodation hotelAccommodation) {
        this.departureAirport = departureAirport;
        this.arrivalAirport = arrivalAirport;
        this.departureDate = departureDate;
        this.arrivalDate = arrivalDate;
        this.hotelAccommodation = hotelAccommodation;
    }

    public String getDepartureAirport() { return departureAirport; }
    public void setDepartureAirport(String departureAirport) { this.departureAirport = departureAirport; }

    public String getArrivalAirport() { return arrivalAirport; }
    public void setArrivalAirport(String arrivalAirport) { this.arrivalAirport = arrivalAirport; }

    public LocalDateTime getDepartureDate() { return departureDate; }
    public void setDepartureDate(LocalDateTime departureDate) { this.departureDate = departureDate; }

    public LocalDateTime getArrivalDate() { return arrivalDate; }
    public void setArrivalDate(LocalDateTime arrivalDate) { this.arrivalDate = arrivalDate; }

    public HotelAccommodation getHotelAccommodation() { return hotelAccommodation; }
    public void setHotelAccommodation(HotelAccommodation hotelAccommodation) {
        this.hotelAccommodation = hotelAccommodation;
    }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private String departureAirport;
        private String arrivalAirport;
        private LocalDateTime departureDate;
        private LocalDateTime arrivalDate;
        private HotelAccommodation hotelAccommodation;

        public Builder departureAirport(String v) { this.departureAirport = v; return this; }
        public Builder arrivalAirport(String v) { this.arrivalAirport = v; return this; }
        public Builder departureDate(LocalDateTime v) { this.departureDate = v; return this; }
        public Builder arrivalDate(LocalDateTime v) { this.arrivalDate = v; return this; }
        public Builder hotelAccommodation(HotelAccommodation v) { this.hotelAccommodation = v; return this; }

        public TripLeg build() {
            return new TripLeg(departureAirport, arrivalAirport, departureDate, arrivalDate, hotelAccommodation);
        }
    }
}
