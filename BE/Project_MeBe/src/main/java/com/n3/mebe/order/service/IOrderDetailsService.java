package com.n3.mebe.order.service;

import com.n3.mebe.order.dto.response.OrderDetailsResponse;

import java.util.List;

public interface IOrderDetailsService {

     List<OrderDetailsResponse> getOrderDetailsById(int orderId);
}
