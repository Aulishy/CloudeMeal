package com.cm.commodity.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.cm.constant.MessageConstant;
import com.cm.dto.DishDTO;
import com.cm.dto.DishPageQueryDTO;
import com.cm.entity.Dish;
import com.cm.entity.DishFlavor;
import com.cm.exception.BaseException;
import com.cm.exception.DeletionNotAllowedException;
import com.cm.commodity.mapper.DishFlavorMapper;
import com.cm.commodity.mapper.DishMapper;
import com.cm.commodity.mapper.SetmealDishMapper;
import com.cm.commodity.mapper.SetmealMapper;
import com.cm.result.PageResult;
import com.cm.commodity.service.DishService;
import com.cm.vo.DishVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class DishServiceImpl implements DishService {
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private DishFlavorMapper dishFlavorMapper;
    @Autowired
    private SetmealMapper setmealMapper;

    @Transactional
    @CacheEvict(cacheNames = "dishCache", key = "'dish_' + #dishDTO.categoryId")
    public void saveWithFlavor(DishDTO dishDTO) {
        Dish dish=new Dish();
        BeanUtils.copyProperties(dishDTO,dish);//属性名称一致才能拷贝
        //向菜品表中插入一条数据
        dishMapper.insert(dish);

        //向口味表中插入多条数据
        List<DishFlavor> flavors = dishDTO.getFlavors();
        if(flavors != null && flavors.size() > 0){
            flavors.forEach(dishFlavor -> {
                dishFlavor.setDishId(dish.getId());//遍历集合中的每个元素，给每个元素设置dishId
            });
            dishFlavorMapper.insertBatch(flavors);
        }
    }

    public PageResult pageQuery(DishPageQueryDTO dishPageQueryDTO) {
        //分页查询
        PageHelper.startPage(dishPageQueryDTO.getPage(),dishPageQueryDTO.getPageSize());
        Page<DishVO> page = dishMapper.pageQuery(dishPageQueryDTO);
        return new PageResult(page.getTotal(),page.getResult());
    }

    @Transactional
    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void deleteBatch(List<Long> ids) {
        //判断菜品是否在售以及被关联
        for (Long id : ids) {
            Dish dish = dishMapper.getById(id);
            if (dish == null) {
                throw new BaseException("菜品不存在，ID：" + id);
                // 或 continue;  // 跳过不存在的
            }
            if(dish.getStatus() == 1){
                throw new DeletionNotAllowedException(MessageConstant.DISH_ON_SALE);
            }
            List<Long> setmealIds = setmealMapper.getSetmealIdsByDishId(ids);
            if(setmealIds != null && setmealIds.size() > 0){
                //当前菜品被关联，不能删除
                throw new DeletionNotAllowedException(MessageConstant.DISH_BE_RELATED_BY_SETMEAL);
            }

            //根据菜品id集合批量删除菜品数据
            dishFlavorMapper.deleteByDishIds(ids);
            dishMapper.deleteByIds(ids);
        }
    }

    public DishVO getByIdWithFlavor(Long id) {
        //修改dish表
        Dish dish = dishMapper.getById(id);
        //查找相关的口味数据
        List<DishFlavor> flavors =dishFlavorMapper.getByDishId(id);
        DishVO dishVO = new DishVO();
        BeanUtils.copyProperties(dish,dishVO);
        dishVO.setFlavors(flavors);
        return dishVO;
    }

    @Transactional
    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void updateWithFlavor(DishDTO dishDTO) {
        //修改dish表
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO,dish);
        dishMapper.update(dish);
        //删除口味表相关的数据
        dishFlavorMapper.deleteByDishId(dishDTO.getId());
        //插入口味表相关的数据
        List<DishFlavor> flavors = dishDTO.getFlavors();
        if(flavors != null && flavors.size() > 0){
            flavors.forEach(dishFlavor -> {
                dishFlavor.setDishId(dishDTO.getId());
            });
            dishFlavorMapper.insertBatch(flavors);
        }

    }

    public List<Dish> getByCategoryId(Long categoryId) {
        Dish dish = new Dish().builder().categoryId(categoryId).status(1).build();
        return dishMapper.getByCategoryId(dish);
    }

    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void startOrStop(Integer status, Long id){
        Dish dish = Dish.builder().id(id).status(status).build();
        dishMapper.update(dish);
    }

    @Cacheable(cacheNames = "dishCache", key = "'dish_' + #dish.categoryId")
    public List<DishVO> listWithFlavor(Dish dish) {
        List<Dish> dishList = dishMapper.getByCategoryId(dish);//根据分类id查询

        List<DishVO> dishVOList = new ArrayList<>();

        for (Dish d : dishList) {
            DishVO dishVO = new DishVO();
            BeanUtils.copyProperties(d,dishVO);

            //根据菜品id查询对应的口味
            List<DishFlavor> flavors = dishFlavorMapper.getByDishId(d.getId());
            dishVO.setFlavors(flavors);
            dishVOList.add(dishVO);
        }

        return dishVOList;
    }

}
