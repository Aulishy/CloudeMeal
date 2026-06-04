package com.cm.order.service.impl;

import com.cm.context.BaseContext;
import com.cm.dto.ShoppingCartDTO;
import com.cm.entity.Dish;
import com.cm.entity.Setmeal;

import com.cm.entity.ShoppingCart;
import com.cm.order.client.CommodityClient;
import com.cm.order.mapper.ShoppingCartMapper;
import com.cm.order.service.ShoppingCartService;
import com.cm.result.Result;
import com.cm.vo.DishVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class ShoppingCartServiceImpl implements ShoppingCartService {
    @Autowired
    private ShoppingCartMapper shoppingCartMapper;
    @Autowired
    private CommodityClient commodityClient;


    @Transactional
    public void add(ShoppingCartDTO shoppingCartDTO){
        log.info("添加购物车：{}", shoppingCartDTO);
        ShoppingCart shoppingCart = new ShoppingCart();
        BeanUtils.copyProperties(shoppingCartDTO, shoppingCart);
        Long userId = BaseContext.getCurrentId();
        shoppingCart.setUserId(userId);
        List<ShoppingCart> list = shoppingCartMapper.list(shoppingCart);
        //判断商品是否在购物车中存在
        if (list != null && list.size() > 0) {
            ShoppingCart cart = list.get(0);
            cart.setNumber(cart.getNumber() + 1);
            shoppingCartMapper.update(cart);
        }
        else {
            //判断是否为套餐
            if (shoppingCartDTO.getSetmealId() != null) {
                // 微服务调用：通过 OpenFeign 调用商品微服务获取套餐信息
                Result<Setmeal> setmealResult = commodityClient.getSetmealById(shoppingCartDTO.getSetmealId());
                Setmeal setmeal = setmealResult.getData();
                shoppingCart.setName(setmeal.getName());
                shoppingCart.setSetmealId(setmeal.getId());
                shoppingCart.setImage(setmeal.getImage());
                shoppingCart.setAmount(setmeal.getPrice());
            }else{
                // 微服务调用：通过 OpenFeign 调用商品微服务获取菜品信息
                Result<DishVO> dishResult = commodityClient.getDishById(shoppingCartDTO.getDishId());
                DishVO dishVO = dishResult.getData();
                shoppingCart.setDishId(dishVO.getId());
                shoppingCart.setName(dishVO.getName());
                shoppingCart.setImage(dishVO.getImage());
                shoppingCart.setAmount(dishVO.getPrice());
            }
            shoppingCart.setNumber(1);
            shoppingCart.setCreateTime(LocalDateTime.now());
            shoppingCartMapper.insert(shoppingCart);
        }
        //如果存在，数量+1
        //如果不存在，添加到购物车，数量默认为1
    }
    public List<ShoppingCart> list(){
        Long userId = BaseContext.getCurrentId();
        ShoppingCart shoppingCart =ShoppingCart.builder()
                .userId(userId)
                .build();
        return shoppingCartMapper.list(shoppingCart);
    }

    public void clean(){
        Long userId = BaseContext.getCurrentId();
        shoppingCartMapper.deleteByUserId(userId);
    }

    public  void update(ShoppingCartDTO shoppingCartDTO){
        log.info("修改购物车：{}", shoppingCartDTO);
        //先查询这条数据，获取数量
        ShoppingCart shoppingCart = new ShoppingCart();
        BeanUtils.copyProperties(shoppingCartDTO, shoppingCart);
        Long userId = BaseContext.getCurrentId();
        shoppingCart.setUserId(userId);
        List<ShoppingCart> list = shoppingCartMapper.list(shoppingCart);
        shoppingCart = list.get(0);
        if(shoppingCart.getNumber() >=1)
        shoppingCart.setNumber(shoppingCart.getNumber()-1);
        shoppingCartMapper.update(shoppingCart);
    }
}
