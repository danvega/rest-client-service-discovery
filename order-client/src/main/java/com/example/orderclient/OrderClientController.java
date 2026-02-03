package com.example.orderclient;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/orders")
public class OrderClientController {

    private final OrderClient orderClient;

    public OrderClientController(OrderClient orderClient) {
        this.orderClient = orderClient;
    }

    @GetMapping
    public List<Order> getOrders() {
        return orderClient.getOrders();
    }
}
