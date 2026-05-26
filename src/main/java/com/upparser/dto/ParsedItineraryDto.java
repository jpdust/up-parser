package com.upparser.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class ParsedItineraryDto {

    private String name;
    private List<ParsedTripLegDto> tripLegs;

    public ParsedItineraryDto() {}

    public ParsedItineraryDto(String name, List<ParsedTripLegDto> tripLegs) {
        this.name = name;
        this.tripLegs = tripLegs;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<ParsedTripLegDto> getTripLegs() { return tripLegs; }
    public void setTripLegs(List<ParsedTripLegDto> tripLegs) { this.tripLegs = tripLegs; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private String name;
        private List<ParsedTripLegDto> tripLegs;

        public Builder name(String v) { this.name = v; return this; }
        public Builder tripLegs(List<ParsedTripLegDto> v) { this.tripLegs = v; return this; }

        public ParsedItineraryDto build() { return new ParsedItineraryDto(name, tripLegs); }
    }

    // -----------------------------------------------------------------------

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ParsedTripLegDto {
        private String departureAirport;
        private String arrivalAirport;
        private String departureDate;
        private String arrivalDate;
        private ParsedHotelDto hotelAccommodation;

        public ParsedTripLegDto() {}

        public ParsedTripLegDto(String departureAirport, String arrivalAirport,
                                String departureDate, String arrivalDate,
                                ParsedHotelDto hotelAccommodation) {
            this.departureAirport = departureAirport;
            this.arrivalAirport = arrivalAirport;
            this.departureDate = departureDate;
            this.arrivalDate = arrivalDate;
            this.hotelAccommodation = hotelAccommodation;
        }

        public String getDepartureAirport() { return departureAirport; }
        public void setDepartureAirport(String v) { this.departureAirport = v; }

        public String getArrivalAirport() { return arrivalAirport; }
        public void setArrivalAirport(String v) { this.arrivalAirport = v; }

        public String getDepartureDate() { return departureDate; }
        public void setDepartureDate(String v) { this.departureDate = v; }

        public String getArrivalDate() { return arrivalDate; }
        public void setArrivalDate(String v) { this.arrivalDate = v; }

        public ParsedHotelDto getHotelAccommodation() { return hotelAccommodation; }
        public void setHotelAccommodation(ParsedHotelDto v) { this.hotelAccommodation = v; }

        public static Builder builder() { return new Builder(); }

        public static class Builder {
            private String departureAirport;
            private String arrivalAirport;
            private String departureDate;
            private String arrivalDate;
            private ParsedHotelDto hotelAccommodation;

            public Builder departureAirport(String v) { this.departureAirport = v; return this; }
            public Builder arrivalAirport(String v) { this.arrivalAirport = v; return this; }
            public Builder departureDate(String v) { this.departureDate = v; return this; }
            public Builder arrivalDate(String v) { this.arrivalDate = v; return this; }
            public Builder hotelAccommodation(ParsedHotelDto v) { this.hotelAccommodation = v; return this; }

            public ParsedTripLegDto build() {
                return new ParsedTripLegDto(departureAirport, arrivalAirport,
                        departureDate, arrivalDate, hotelAccommodation);
            }
        }
    }

    // -----------------------------------------------------------------------

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ParsedHotelDto {
        private String hotelName;
        private String hotelAddress;
        private String hotelPhone;

        public ParsedHotelDto() {}

        public ParsedHotelDto(String hotelName, String hotelAddress, String hotelPhone) {
            this.hotelName = hotelName;
            this.hotelAddress = hotelAddress;
            this.hotelPhone = hotelPhone;
        }

        public String getHotelName() { return hotelName; }
        public void setHotelName(String v) { this.hotelName = v; }

        public String getHotelAddress() { return hotelAddress; }
        public void setHotelAddress(String v) { this.hotelAddress = v; }

        public String getHotelPhone() { return hotelPhone; }
        public void setHotelPhone(String v) { this.hotelPhone = v; }

        public static Builder builder() { return new Builder(); }

        public static class Builder {
            private String hotelName;
            private String hotelAddress;
            private String hotelPhone;

            public Builder hotelName(String v) { this.hotelName = v; return this; }
            public Builder hotelAddress(String v) { this.hotelAddress = v; return this; }
            public Builder hotelPhone(String v) { this.hotelPhone = v; return this; }

            public ParsedHotelDto build() {
                return new ParsedHotelDto(hotelName, hotelAddress, hotelPhone);
            }
        }
    }
}
