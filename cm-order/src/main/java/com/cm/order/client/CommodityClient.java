package com.cm.order.client;

import com.cm.dto.StockDeductionDTO;
import com.cm.entity.Dish;
import com.cm.entity.Setmeal;
import com.cm.result.Result;
import com.cm.vo.DishVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

// name = "cm-commodity" 告诉 Spring，这个请求要发给 Nacos 里的商品微服务
@FeignClient(name = "cm-commodity")
public interface CommodityClient {

    /**
     * 去商品微服务查询菜品信息
     * 注意：这里的路径必须和 cm-commodity 里 DishController 的路径一模一样！
     */
    @GetMapping("/admin/dish/{id}")
    Result<DishVO> getDishById(@PathVariable("id") Long id);

    /**
     * 去商品微服务查询套餐信息
     */
    @GetMapping("/admin/setmeal/{id}")
    Result<Setmeal> getSetmealById(@PathVariable("id") Long id);

    @PostMapping("/inner/stock/deduct")
    Result deductStock(@RequestBody List<StockDeductionDTO> stockDeductionList);

    @PostMapping("/inner/stock/release")
    Result releaseStock(@RequestBody List<StockDeductionDTO> stockDeductionList);
}
