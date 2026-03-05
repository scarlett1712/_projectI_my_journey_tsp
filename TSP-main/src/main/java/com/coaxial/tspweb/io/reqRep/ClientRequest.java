package com.coaxial.tspweb.io.reqRep;

import java.util.ArrayList;

/**
 * Đại diện cho dữ liệu từ client: danh sách địa chỉ dạng text (String)
 */
public class ClientRequest {
    private ArrayList<String> locations;

    public ClientRequest() {
    }

    public ClientRequest(ArrayList<String> locations) {
        this.locations = locations;
    }

    public ArrayList<String> getLocations() {
        return locations;
    }

    public void setLocations(ArrayList<String> locations) {
        this.locations = locations;
    }

    @Override
    public String toString() {
        return "ClientRequest{locations=" + locations + '}';
    }
}