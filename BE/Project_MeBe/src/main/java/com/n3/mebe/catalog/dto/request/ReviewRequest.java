package com.n3.mebe.catalog.dto.request;

import lombok.Data;

@Data
public class ReviewRequest {

    private int reviewId;
    private int userId;
    private int productId;
    private String rate;
    private String comment;
}
