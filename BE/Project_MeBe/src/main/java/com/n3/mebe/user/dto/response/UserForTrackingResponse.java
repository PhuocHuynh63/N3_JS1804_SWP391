package com.n3.mebe.user.dto.response;

import lombok.Data;

import java.util.List;

@Data
public class UserForTrackingResponse {

    private int userId;
    private List<UserOrderForTrackingResponse> order;
}
