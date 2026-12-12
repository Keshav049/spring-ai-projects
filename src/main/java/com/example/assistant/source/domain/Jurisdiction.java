package com.example.assistant.source.domain;

import java.util.Arrays;

public enum Jurisdiction {
    IN,
    IN_AN,
    IN_AP,
    IN_AR,
    IN_AS,
    IN_BR,
    IN_CH,
    IN_CT,
    IN_DH,
    IN_DL,
    IN_GA,
    IN_GJ,
    IN_HR,
    IN_HP,
    IN_JK,
    IN_JH,
    IN_KA,
    IN_KL,
    IN_LA,
    IN_LD,
    IN_MP,
    IN_MH,
    IN_MN,
    IN_ML,
    IN_MZ,
    IN_NL,
    IN_OD,
    IN_PY,
    IN_PB,
    IN_RJ,
    IN_SK,
    IN_TN,
    IN_TG,
    IN_TR,
    IN_UP,
    IN_UT,
    IN_WB;

    public String code() {
        return name().replace('_', '-');
    }

    public static Jurisdiction fromCode(String code) {
        return Arrays.stream(values())
                .filter(value -> value.code().equalsIgnoreCase(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported jurisdiction"));
    }
}
