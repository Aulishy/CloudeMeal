package com.cm.order.service;

import com.cm.dto.ShoppingCartDTO;
import com.cm.entity.ShoppingCart;

import java.util.List;

public interface ShoppingCartService {
    void add(ShoppingCartDTO shoppingCartDTO);

    List<ShoppingCart> list();

    void clean();

    void update(ShoppingCartDTO shoppingCartDTO);
}
