package com.coherentsolutions.java.restapi.testing;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    public static void main(String[] args) {
        String writeToken =
                TokenManager.getInstance()
                        .getWriteToken();

        String readToken =
                TokenManager.getInstance()
                        .getReadToken();

        System.out.println("WRITE TOKEN: " + writeToken);
        System.out.println("READ TOKEN: " + readToken);

    }
}
