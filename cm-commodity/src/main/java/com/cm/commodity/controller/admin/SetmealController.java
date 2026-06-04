package com.cm.commodity.controller.admin;

import com.cm.dto.SetmealDTO;
import com.cm.dto.SetmealPageQueryDTO;
import com.cm.entity.Dish;
import com.cm.entity.Setmeal;
import com.cm.result.PageResult;
import com.cm.result.Result;
import com.cm.commodity.service.SetmealService;
import com.cm.vo.SetmealVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.annotations.Delete;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/admin/setmeal")
@Api(tags = "套餐管理")
@Slf4j
public class SetmealController {

    @Autowired
    private SetmealService setmealService;
    @GetMapping("/page")
    @ApiOperation("套餐分页查询")
    public Result<PageResult> page(SetmealPageQueryDTO setmealPageQueryDTO){
        PageResult pageResult=setmealService.pageQuery(setmealPageQueryDTO);
        return Result.success(pageResult);
    }

    @PostMapping
    @ApiOperation("新增套餐接口")
    @CacheEvict(cacheNames="setmealCache",key="#categoryId")
    public Result save(@RequestBody SetmealDTO setmealDTO){
        setmealService.insertMeal(setmealDTO);
        return Result.success();
    }

    @GetMapping("/{id}")
    @ApiOperation("根据id查找套餐信息")
    @Cacheable(cacheNames="setmealCache",key="#id")
    public Result<SetmealVO> getById(@PathVariable Long id) {
        SetmealVO setmealvo=setmealService.getByIdWithDish(id);
        return Result.success(setmealvo);
    }
    @PutMapping
    @ApiOperation("修改套餐接口")
    @CacheEvict(cacheNames="setmealCache",allEntries = true)
    public Result update(@RequestBody SetmealDTO setmealDTO){
        setmealService.update(setmealDTO);
        return Result.success();
    }

    @DeleteMapping
    @ApiOperation("批量删除套餐接口")
    @CacheEvict(cacheNames="setmealCache",allEntries = true)
    public Result delete(@RequestParam List<Long> ids){
        setmealService.deleteBatch(ids);
        return Result.success();
    }

    @PostMapping("/status/{status}")
    @ApiOperation("起售、停售套餐接口")
    @CacheEvict(cacheNames="setmealCache",allEntries = true)
    public Result startOrStop(@PathVariable Integer status,Long id){
        setmealService.startOrStop(status,id);
        return Result.success();
    }
}
