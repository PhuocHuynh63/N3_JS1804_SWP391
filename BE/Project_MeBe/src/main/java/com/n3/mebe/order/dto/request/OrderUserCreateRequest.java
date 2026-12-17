package com.n3.mebe.order.dto.request;

import lombok.Data;

//Day la class cho guest
@Data
public class OrderUserCreateRequest {

    private String firstName;
    private String lastName;
    private String email;
    private String phoneNumber;
    //địa chỉ của guest
    private String address;
}
