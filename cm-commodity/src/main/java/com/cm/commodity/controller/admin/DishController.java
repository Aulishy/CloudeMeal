package com.cm.commodity.controller.admin;

import com.cm.dto.DishDTO;
import com.cm.dto.DishPageQueryDTO;
import com.cm.entity.Dish;
import com.cm.result.PageResult;
import com.cm.result.Result;
import com.cm.commodity.service.DishService;
import com.cm.vo.DishVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/admin/dish")
@Api(tags = "菜品管理")
@Slf4j
public class DishController {
    @Autowired
    private DishService dishService;

    @PostMapping
    @ApiOperation("新增菜品接口")
    public Result save(@RequestBody DishDTO dishDTO){
        log.info("新增菜品：{}", dishDTO);
        dishService.saveWithFlavor(dishDTO);
        return Result.success();
    }
    
    @GetMapping("/page")
    @ApiOperation("菜品分页查询")
    public Result<PageResult> page(DishPageQueryDTO dishPageQueryDTO){
        log.info("分页查询：{}", dishPageQueryDTO);
        PageResult pageResult = dishService.pageQuery(dishPageQueryDTO);
        return Result.success(pageResult);
    }


    @DeleteMapping
    @ApiOperation("删除菜品接口")
    public Result delete(@RequestParam List<Long> ids) {
        dishService.deleteBatch(ids);
        return Result.success();
    }

    //修改菜品
    @GetMapping("/{id}")
    @ApiOperation("根据id查找菜品信息")
    public Result<DishVO> getById(@PathVariable Long id) {
        log.info("根据id查询菜品信息：{}", id);
        DishVO dishVO = dishService.getByIdWithFlavor(id);
        return Result.success(dishVO);
    }

    @PutMapping
    @ApiOperation("修改菜品接口")
    public Result update(@RequestBody DishDTO dishDTO) {
        log.info("修改菜品信息：{}", dishDTO);
        dishService.updateWithFlavor(dishDTO);
        return Result.success();
    }
    
    @GetMapping("/list")
    @ApiOperation("根据id查询套餐接口")
    public Result<List<Dish>> getDishById( Long categoryId){
        log.info("根据id查询套餐接口：{}", categoryId);
        List<Dish> list=dishService.getByCategoryId(categoryId);
        return  Result.success(list);
    }

    @PostMapping("/status/{status}")
    @ApiOperation("起售停售接口")
    public Result startOrStop(@PathVariable Integer status, Long id){
        log.info("起售停售接口：{}", status, id);
        dishService.startOrStop(status, id);
        return Result.success();
    }
}
