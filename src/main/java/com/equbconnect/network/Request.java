package com.equbconnect.network;

import com.google.gson.JsonObject;

/**
 * Standard JSON request envelope sent from EqubClient to EqubServer over TCP.
 */
public class Request {

    private String action;
    private String token;
    private JsonObject payload;

    public Request() {
        this.payload = new JsonObject();
    }

    public Request(String action, String token, JsonObject payload) {
        this.action = action;
        this.token = token;
        this.payload = payload == null ? new JsonObject() : payload;
    }

    public String getAction() {
        return action;
    }

    public String getToken() {
        return token;
    }

    public JsonObject getPayload() {
        return payload == null ? new JsonObject() : payload;
    }
}
