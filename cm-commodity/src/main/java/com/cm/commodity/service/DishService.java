package com.cm.commodity.service;

import com.cm.dto.DishDTO;
import com.cm.dto.DishPageQueryDTO;
import com.cm.entity.Dish;
import com.cm.result.PageResult;
import com.cm.vo.DishVO;

import java.util.List;


public interface DishService {
    void saveWithFlavor(DishDTO dishDTO) ;

    PageResult pageQuery(DishPageQueryDTO dishPageQueryDTO);

    void deleteBatch(List<Long> id);

    DishVO getByIdWithFlavor(Long id);

    void updateWithFlavor(DishDTO dishDTO);


    List<Dish> getByCategoryId(Long categoryId);

    void startOrStop(Integer status, Long id);
    List<DishVO> listWithFlavor(Dish dish);

}
