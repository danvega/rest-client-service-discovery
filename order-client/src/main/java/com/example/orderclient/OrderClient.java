package com.example.orderclient;

import java.util.List;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class OrderClient {

    private final RestClient restClient;

    public OrderClient(@LoadBalanced RestClient.Builder loadBalanced) {
        this.restClient = loadBalanced
                .baseUrl("http://order-service")
                .build();
    }

    public List<Order> getOrders() {
        return restClient.get()
                .uri("/api/orders")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }
}
