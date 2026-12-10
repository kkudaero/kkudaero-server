package com.kkudaero.server.domain.seller.entity;

import com.kkudaero.server.global.entity.BaseTimeEntity;
import com.kkudaero.server.global.util.EncryptedStringConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "sellers")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Seller extends BaseTimeEntity {

    public static final int EMAIL_MAX_LENGTH = 320;
    public static final int NAME_MAX_LENGTH = 50;
    public static final int BUSINESS_NAME_MAX_LENGTH = 100;
    public static final int MAIL_ORDER_SALES_NUMBER_MAX_LENGTH = 50;
    public static final int ECOMMERCE_BUSINESS_CODE_MAX_LENGTH = 50;

    private static final int PASSWORD_HASH_MAX_LENGTH = 100;
    private static final int ENCRYPTED_COLUMN_LENGTH = 512;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = EMAIL_MAX_LENGTH)
    private String email;

    @Column(length = PASSWORD_HASH_MAX_LENGTH)
    private String passwordHash;

    @Column(unique = true, updatable = false)
    private Long kakaoId;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(length = ENCRYPTED_COLUMN_LENGTH)
    private String name;

    @Column(length = BUSINESS_NAME_MAX_LENGTH)
    private String businessName;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(length = ENCRYPTED_COLUMN_LENGTH)
    private String businessRegistrationNumber;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(length = ENCRYPTED_COLUMN_LENGTH)
    private String mailOrderSalesNumber;

    @Column(length = ECOMMERCE_BUSINESS_CODE_MAX_LENGTH)
    private String ecommerceBusinessCode;

    private Seller(String email, String passwordHash, Long kakaoId) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.kakaoId = kakaoId;
    }

    public static Seller create(String email, String passwordHash) {
        return new Seller(email, passwordHash, null);
    }

    public static Seller createWithKakao(Long kakaoId, String email) {
        return new Seller(email, null, kakaoId);
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    public LoginProvider getLoginProvider() {
        return kakaoId == null ? LoginProvider.EMAIL : LoginProvider.KAKAO;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void changeName(String name) {
        this.name = name;
    }

    public void changeBusiness(SellerBusiness business) {
        this.businessName = business.businessName();
        this.businessRegistrationNumber = business.businessRegistrationNumber();
        this.mailOrderSalesNumber = business.mailOrderSalesNumber();
        this.ecommerceBusinessCode = business.ecommerceBusinessCode();
    }
}
