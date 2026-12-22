package com.equbconnect.network;

import com.google.gson.JsonObject;

/**
 * Standard JSON response envelope returned from EqubServer to EqubClient over TCP.
 */
public class Response {

    private boolean success;
    private String message;
    private JsonObject data;

    public Response() {
        this.data = new JsonObject();
    }

    public Response(boolean success, String message, JsonObject data) {
        this.success = success;
        this.message = message;
        this.data = data == null ? new JsonObject() : data;
    }

    public static Response ok(String message, JsonObject data) {
        return new Response(true, message, data);
    }

    public static Response ok(String message) {
        return new Response(true, message, new JsonObject());
    }

    public static Response error(String message) {
        return new Response(false, message, new JsonObject());
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public JsonObject getData() {
        return data == null ? new JsonObject() : data;
    }
}
