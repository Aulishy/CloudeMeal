package com.cm.commodity.controller.inner;

import com.cm.commodity.service.DishService;
import com.cm.dto.StockDeductionDTO;
import com.cm.result.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/inner/stock")
public class InnerStockController {

    @Autowired
    private DishService dishService;

    @PostMapping("/deduct")
    public Result deductStock(@RequestBody List<StockDeductionDTO> stockDeductionList) {
        try {
            dishService.deductStock(stockDeductionList);
            return Result.success();
        } catch (Exception ex) {
            return Result.error(ex.getMessage());
        }
    }

    @PostMapping("/release")
    public Result releaseStock(@RequestBody List<StockDeductionDTO> stockDeductionList) {
        try {
            dishService.releaseStock(stockDeductionList);
            return Result.success();
        } catch (Exception ex) {
            return Result.error(ex.getMessage());
        }
    }
}
