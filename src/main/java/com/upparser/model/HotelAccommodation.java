package com.upparser.model;

public class HotelAccommodation {

    private String hotelName;
    private String hotelAddress;
    private String hotelPhone;

    public HotelAccommodation() {}

    public HotelAccommodation(String hotelName, String hotelAddress, String hotelPhone) {
        this.hotelName = hotelName;
        this.hotelAddress = hotelAddress;
        this.hotelPhone = hotelPhone;
    }

    public String getHotelName() { return hotelName; }
    public void setHotelName(String hotelName) { this.hotelName = hotelName; }

    public String getHotelAddress() { return hotelAddress; }
    public void setHotelAddress(String hotelAddress) { this.hotelAddress = hotelAddress; }

    public String getHotelPhone() { return hotelPhone; }
    public void setHotelPhone(String hotelPhone) { this.hotelPhone = hotelPhone; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private String hotelName;
        private String hotelAddress;
        private String hotelPhone;

        public Builder hotelName(String hotelName) { this.hotelName = hotelName; return this; }
        public Builder hotelAddress(String hotelAddress) { this.hotelAddress = hotelAddress; return this; }
        public Builder hotelPhone(String hotelPhone) { this.hotelPhone = hotelPhone; return this; }

        public HotelAccommodation build() {
            return new HotelAccommodation(hotelName, hotelAddress, hotelPhone);
        }
    }
}
