package com.learninge.app.data.remote;

/**
 * Token phiên mới của máy này.
 */
public record RemoteToken(String token, long expiresAtMillis) {

    @Override
    public String toString() {
        // Không để token lọt vào log.
        return "RemoteToken";
    }
}
