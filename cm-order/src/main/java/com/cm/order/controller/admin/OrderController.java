package com.cm.order.controller.admin;

import com.cm.dto.OrdersCancelDTO;
import com.cm.dto.OrdersConfirmDTO;
import com.cm.dto.OrdersPageQueryDTO;
import com.cm.dto.OrdersRejectionDTO;
import com.cm.entity.OrderOutboxMessage;
import com.cm.result.PageResult;
import com.cm.result.Result;
import com.cm.order.service.OrderOutboxService;
import com.cm.order.service.OrderService;
import com.cm.vo.OrderStatisticsVO;
import com.cm.vo.OrderVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController("adminOrderController")
@RequestMapping("/admin/order")
@Api(tags = "管理端订单管理接口")
@Slf4j
public class OrderController {
    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderOutboxService orderOutboxService;
    @GetMapping("/detail/{id}")
    @ApiOperation("根据id查看订单详情")
    public Result<OrderVO> getById(@PathVariable Long id){
        log.info("查看订单详情"+id);
        OrderVO orderDetails = orderService.orderDetail(id);
        return Result.success(orderDetails);
    }
    @GetMapping("/conditionSearch")
    @ApiOperation("订单搜索")
    public Result<PageResult> conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO){
        PageResult pageResult = orderService.pageQuery(ordersPageQueryDTO);
        return Result.success(pageResult);
    }

    @GetMapping("/statistics")
    @ApiOperation("统计订单数据")
    public Result statistics(){
        OrderStatisticsVO orderStatisticsVO =orderService.statistics();
        return Result.success(orderStatisticsVO);
    }

    @PutMapping("/confirm")
    @ApiOperation("确认订单")
    public Result confirm(@RequestBody OrdersConfirmDTO ordersConfirmDTO){
        orderService.confirm(ordersConfirmDTO);
        return Result.success();
    }
    @PutMapping("/reject")
    @ApiOperation("拒单")
    public Result reject(@RequestBody OrdersRejectionDTO rejectionDTO){
        orderService.reject(rejectionDTO);
        return Result.success();
    }

    @PutMapping("/complete/{id}")
    @ApiOperation("完成订单")
    public Result complete(@PathVariable Long id){
        orderService.complete(id);
        return Result.success();
    }

    @PutMapping("/cancel")
    @ApiOperation("取消订单")
    public Result cancel(@RequestBody OrdersCancelDTO ordersCancelDTO){
        orderService.cancelOrder(ordersCancelDTO);
        return Result.success();
    }

    @PutMapping("/delivery/{id}")
    @ApiOperation("派送订单")
    public Result delivery(@PathVariable Long id){
        orderService.delivery(id);
        return Result.success();
    }

    @GetMapping("/outbox/status/{status}")
    @ApiOperation("查询订单消息状态列表")
    public Result<List<OrderOutboxMessage>> listOutboxMessages(@PathVariable Integer status,
                                                               @RequestParam(required = false) Integer limit) {
        return Result.success(orderOutboxService.listMessagesByStatus(status, limit));
    }

    @PutMapping("/outbox/retry/{id}")
    @ApiOperation("手动重试订单消息")
    public Result retryOutboxMessage(@PathVariable Long id) {
        orderOutboxService.retryMessage(id);
        return Result.success();
    }
}
