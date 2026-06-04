package com.cm.commodity.service;

import com.cm.dto.SetmealDTO;
import com.cm.dto.SetmealPageQueryDTO;
import com.cm.entity.Dish;
import com.cm.entity.Setmeal;
import com.cm.result.PageResult;
import com.cm.vo.DishItemVO;
import com.cm.vo.SetmealVO;

import java.util.List;

public interface SetmealService {
    PageResult pageQuery(SetmealPageQueryDTO setmealPageQueryDTO);

    void insertMeal(SetmealDTO setmealDTO);

    void update(SetmealDTO setmealDTO);

    SetmealVO getByIdWithDish(Long id);

    void deleteBatch(List<Long> ids);

    void startOrStop(Integer status, Long id);
    /**
     * 条件查询
     * @param setmeal
     * @return
     */
    List<Setmeal> list(Setmeal setmeal);

    /**
     * 根据id查询菜品选项
     * @param id
     * @return
     */
    List<DishItemVO> getDishItemById(Long id);
}
