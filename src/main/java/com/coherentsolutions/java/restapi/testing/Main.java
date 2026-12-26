package com.coherentsolutions.java.restapi.testing;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    private static final String BASE_URL =
            System.getProperty("baseUrl", "http://localhost:49000");
    private static String maskToken(String token) {
        if (token == null) return "null";
        int prefix = Math.min(6, token.length());
        return token.substring(0, prefix) + "... (len=" + token.length() + ")";
    }

    public static void main(String[] args) {
        try {
            TokenManager tokenManager = TokenManager.getInstance(BASE_URL);
            String writeToken = tokenManager.getWriteToken();
            String readToken = tokenManager.getReadToken();
            System.out.println("WRITE TOKEN: " + maskToken(writeToken));
            System.out.println("READ TOKEN: " + maskToken(readToken));
        }
           catch (Exception e) {
                     System.err.println("Failed to obtain tokens: " + e.getMessage());
                      System.exit(1);
           }
    }
}
