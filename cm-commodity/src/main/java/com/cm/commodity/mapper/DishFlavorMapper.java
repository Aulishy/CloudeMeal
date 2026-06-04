package com.cm.commodity.mapper;

import com.cm.entity.DishFlavor;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
@Mapper
public interface DishFlavorMapper {
    /*
        *批量插入
     */
    void insertBatch(List<DishFlavor> flavors) ;

    @Delete("delete from dish_flavor where dish_id=#{id1}")
    void deleteByDishId(Long id1);

    void deleteByDishIds(List<Long> ids);
    @Select("select * from dish_flavor where dish_id=#{id}")
    List<DishFlavor> getByDishId(Long id);
}
