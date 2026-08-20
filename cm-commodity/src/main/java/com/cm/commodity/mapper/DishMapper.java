package com.cm.commodity.mapper;

import com.github.pagehelper.Page;
import com.cm.annotation.AutoFill;
import com.cm.dto.DishPageQueryDTO;
import com.cm.entity.Dish;
import com.cm.enumeration.OperationType;
import com.cm.vo.DishVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface DishMapper {

    /**
     * 根据分类id查询菜品数量
     * @param categoryId
     * @return
     */
    @Select("select count(id) from dish where category_id = #{categoryId}")
    Integer countByCategoryId(Long categoryId);

    /**
     * 新增菜品数据
     * @param dish
     */
    @AutoFill(value = OperationType.INSERT)
    void insert(Dish dish);

    Page<DishVO> pageQuery(DishPageQueryDTO dishPageQueryDTO);


    Dish getById( Long id);

    @Delete("delete from dish where id = #{id}")
    void deleteById(Long id1);

    void deleteByIds(List<Long> ids);

    @AutoFill(value = OperationType.UPDATE)
    void update(Dish dish);

    List<Dish> getByCategoryId(Dish dish);

    int deductStock(@Param("dishId") Long dishId, @Param("number") Integer number);

    int releaseStock(@Param("dishId") Long dishId, @Param("number") Integer number);
}
