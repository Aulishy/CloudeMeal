package com.cm.commodity.service.impl;

import com.cm.commodity.mapper.DishFlavorMapper;
import com.cm.commodity.mapper.DishMapper;
import com.cm.commodity.mapper.SetmealDishMapper;
import com.cm.commodity.mapper.SetmealMapper;
import com.cm.commodity.mapper.StockReservationMapper;
import com.cm.commodity.service.DishService;
import com.cm.constant.MessageConstant;
import com.cm.dto.DishDTO;
import com.cm.dto.DishPageQueryDTO;
import com.cm.dto.StockDeductionDTO;
import com.cm.entity.Dish;
import com.cm.entity.DishFlavor;
import com.cm.entity.SetmealDish;
import com.cm.entity.StockReservation;
import com.cm.exception.BaseException;
import com.cm.exception.DeletionNotAllowedException;
import com.cm.result.PageResult;
import com.cm.vo.DishVO;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@Slf4j
public class DishServiceImpl implements DishService {
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private DishFlavorMapper dishFlavorMapper;
    @Autowired
    private SetmealMapper setmealMapper;
    @Autowired
    private SetmealDishMapper setmealDishMapper;
    @Autowired
    private StockReservationMapper stockReservationMapper;

    @Override
    @Transactional
    @CacheEvict(cacheNames = "dishCache", key = "'dish_' + #dishDTO.categoryId")
    public void saveWithFlavor(DishDTO dishDTO) {
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO, dish);
        dishMapper.insert(dish);

        List<DishFlavor> flavors = dishDTO.getFlavors();
        if (flavors != null && !flavors.isEmpty()) {
            flavors.forEach(dishFlavor -> dishFlavor.setDishId(dish.getId()));
            dishFlavorMapper.insertBatch(flavors);
        }
    }

    @Override
    public PageResult pageQuery(DishPageQueryDTO dishPageQueryDTO) {
        PageHelper.startPage(dishPageQueryDTO.getPage(), dishPageQueryDTO.getPageSize());
        Page<DishVO> page = dishMapper.pageQuery(dishPageQueryDTO);
        return new PageResult(page.getTotal(), page.getResult());
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void deleteBatch(List<Long> ids) {
        for (Long id : ids) {
            Dish dish = dishMapper.getById(id);
            if (dish == null) {
                throw new BaseException("dish not found, id=" + id);
            }
            if (dish.getStatus() == 1) {
                throw new DeletionNotAllowedException(MessageConstant.DISH_ON_SALE);
            }
            List<Long> setmealIds = setmealMapper.getSetmealIdsByDishId(ids);
            if (setmealIds != null && !setmealIds.isEmpty()) {
                throw new DeletionNotAllowedException(MessageConstant.DISH_BE_RELATED_BY_SETMEAL);
            }

            dishFlavorMapper.deleteByDishIds(ids);
            dishMapper.deleteByIds(ids);
        }
    }

    @Override
    public DishVO getByIdWithFlavor(Long id) {
        Dish dish = dishMapper.getById(id);
        List<DishFlavor> flavors = dishFlavorMapper.getByDishId(id);
        DishVO dishVO = new DishVO();
        BeanUtils.copyProperties(dish, dishVO);
        dishVO.setFlavors(flavors);
        return dishVO;
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void updateWithFlavor(DishDTO dishDTO) {
        Dish dish = new Dish();
        BeanUtils.copyProperties(dishDTO, dish);
        dishMapper.update(dish);

        dishFlavorMapper.deleteByDishId(dishDTO.getId());
        List<DishFlavor> flavors = dishDTO.getFlavors();
        if (flavors != null && !flavors.isEmpty()) {
            flavors.forEach(dishFlavor -> dishFlavor.setDishId(dishDTO.getId()));
            dishFlavorMapper.insertBatch(flavors);
        }
    }

    @Override
    public List<Dish> getByCategoryId(Long categoryId) {
        Dish dish = Dish.builder().categoryId(categoryId).status(1).build();
        return dishMapper.getByCategoryId(dish);
    }

    @Override
    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void startOrStop(Integer status, Long id) {
        Dish dish = Dish.builder().id(id).status(status).build();
        dishMapper.update(dish);
    }

    @Override
    @Cacheable(cacheNames = "dishCache", key = "'dish_' + #dish.categoryId")
    public List<DishVO> listWithFlavor(Dish dish) {
        List<Dish> dishList = dishMapper.getByCategoryId(dish);
        List<DishVO> dishVOList = new ArrayList<>();

        for (Dish d : dishList) {
            DishVO dishVO = new DishVO();
            BeanUtils.copyProperties(d, dishVO);
            List<DishFlavor> flavors = dishFlavorMapper.getByDishId(d.getId());
            dishVO.setFlavors(flavors);
            dishVOList.add(dishVO);
        }

        return dishVOList;
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void deductStock(List<StockDeductionDTO> stockDeductionList) {
        Map<Long, Integer> dishQuantityMap = buildDishQuantityMap(stockDeductionList);
        for (Map.Entry<Long, Integer> entry : dishQuantityMap.entrySet()) {
            int updatedRows = dishMapper.deductStock(entry.getKey(), entry.getValue());
            if (updatedRows == 0) {
                throw new BaseException("stock is not enough");
            }
        }
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void releaseStock(List<StockDeductionDTO> stockDeductionList) {
        Map<Long, Integer> dishQuantityMap = buildDishQuantityMap(stockDeductionList);
        for (Map.Entry<Long, Integer> entry : dishQuantityMap.entrySet()) {
            dishMapper.releaseStock(entry.getKey(), entry.getValue());
        }
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void reserveStock(Long orderId, List<StockDeductionDTO> stockDeductionList) {
        if (orderId == null) {
            throw new BaseException("order id is missing");
        }
        List<StockReservation> existingReservations = stockReservationMapper.listByOrderId(orderId);
        if (existingReservations != null && !existingReservations.isEmpty()) {
            log.info("Stock reservation already exists, orderId={}", orderId);
            return;
        }

        Map<Long, Integer> dishQuantityMap = buildDishQuantityMap(stockDeductionList);
        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<Long, Integer> entry : dishQuantityMap.entrySet()) {
            StockReservation reservation = StockReservation.builder()
                    .orderId(orderId)
                    .dishId(entry.getKey())
                    .quantity(entry.getValue())
                    .status(StockReservation.STATUS_PROCESSING)
                    .createTime(now)
                    .updateTime(now)
                    .build();
            int inserted = stockReservationMapper.insertProcessing(reservation);
            if (inserted == 0) {
                throw new BaseException("stock reservation already exists");
            }
        }

        for (Map.Entry<Long, Integer> entry : dishQuantityMap.entrySet()) {
            int updatedRows = dishMapper.deductStock(entry.getKey(), entry.getValue());
            if (updatedRows == 0) {
                throw new BaseException("stock is not enough");
            }
        }
        stockReservationMapper.markReserved(orderId, LocalDateTime.now());
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "dishCache", allEntries = true)
    public void releaseReservedStock(Long orderId) {
        if (orderId == null) {
            throw new BaseException("order id is missing");
        }
        List<StockReservation> reservations = stockReservationMapper.listByOrderIdAndStatus(
                orderId,
                StockReservation.STATUS_RESERVED
        );
        if (reservations == null || reservations.isEmpty()) {
            log.info("No reserved stock to release, orderId={}", orderId);
            return;
        }

        for (StockReservation reservation : reservations) {
            dishMapper.releaseStock(reservation.getDishId(), reservation.getQuantity());
        }
        stockReservationMapper.markReleased(orderId, StockReservation.STATUS_RESERVED, LocalDateTime.now());
    }

    private Map<Long, Integer> buildDishQuantityMap(List<StockDeductionDTO> stockDeductionList) {
        if (stockDeductionList == null || stockDeductionList.isEmpty()) {
            throw new BaseException("stock item list is empty");
        }

        Map<Long, Integer> dishQuantityMap = new TreeMap<>();
        for (StockDeductionDTO stockDeduction : stockDeductionList) {
            Integer number = stockDeduction.getNumber();
            if (number == null || number <= 0) {
                throw new BaseException("item number is invalid");
            }

            Long dishId = stockDeduction.getDishId();
            if (dishId != null) {
                dishQuantityMap.merge(dishId, number, Integer::sum);
                continue;
            }

            Long setmealId = stockDeduction.getSetmealId();
            if (setmealId == null) {
                throw new BaseException("item id is missing");
            }

            List<SetmealDish> setmealDishList = setmealDishMapper.getDishesBySetmealId(setmealId);
            if (setmealDishList == null || setmealDishList.isEmpty()) {
                throw new BaseException("setmeal has no dishes");
            }

            for (SetmealDish setmealDish : setmealDishList) {
                Integer copies = setmealDish.getCopies() == null ? 1 : setmealDish.getCopies();
                dishQuantityMap.merge(setmealDish.getDishId(), number * copies, Integer::sum);
            }
        }
        return dishQuantityMap;
    }
}
