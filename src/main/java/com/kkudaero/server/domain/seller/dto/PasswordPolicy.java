package com.kkudaero.server.domain.seller.dto;

public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64;
    public static final String PATTERN = "^[\\x21-\\x7E]*$";
    public static final String PATTERN_MESSAGE = "영문, 숫자, 특수문자만 쓸 수 있습니다";
    public static final String DESCRIPTION = "공백 없는 영문·숫자·특수문자 8~64자";

    private PasswordPolicy() {
    }
}
