package com.n3.mebe.voucher.controller;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.voucher.dto.request.VoucherRequest;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.voucher.dto.response.VoucherResponse;
import com.n3.mebe.voucher.service.IVoucherService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/voucher")
@RequiredArgsConstructor
public class VoucherController {

    private final IVoucherService voucherService;

    /**
     * Request from client
     *
     */

    @PostMapping("/create")
    ResponseEntity<ResponseData> createVoucher(@RequestBody VoucherRequest request) {
        boolean check = voucherService.createVoucher(request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Tạo mã khuyến mãi thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Tạo mã khuyến mãi thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PutMapping("/update/vId={id}")
    ResponseEntity<ResponseData> updateVoucher(@PathVariable("id") int id, @RequestBody VoucherRequest request) {
        boolean check = voucherService.updateVoucher(id,request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Chỉnh sửa mã khuyến mãi thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Chỉnh sửa mã khuyến mãi thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PutMapping("/update/active/vId={id}")
    ResponseEntity<ResponseData> setActive(@PathVariable("id") int id, @RequestParam boolean status) {
        boolean check = voucherService.setActive(id ,status);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Chỉnh sửa mã khuyến mãi thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Chỉnh sửa mã khuyến mãi thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PutMapping("/update/public/vId={id}")
    ResponseEntity<ResponseData> setPublic(@PathVariable("id") int id, @RequestParam boolean status) {
        boolean check = voucherService.setPublic(id ,status);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Chỉnh sửa mã khuyến mãi thành công");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Chỉnh sửa mã khuyến mãi thất bại");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @GetMapping("/check_used")
    ResponseEntity<ResponseData> checkUsedVoucher(@RequestParam String code, @RequestParam int userId) {
        boolean check = voucherService.checkUsedVoucher(code ,userId);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Mã khuyến mãi đã được sử dụng");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Mãi khuyến mãi chưa được sử dụng");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @DeleteMapping("/delete/vId={id}")
    ResponseEntity<ResponseData> setPublic(@PathVariable("id") int id) {
        voucherService.deleteVoucher(id);
        ResponseData responseData = new ResponseData();

        responseData.setDescription("Xóa mã khuyến mãi thành công");
        responseData.setSuccess(true);
        responseData.setStatus(200);

        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    /**
     * Response to client
     *
     */

    @GetMapping("/list")
    List<VoucherResponse> getAllVoucher() {
        return  voucherService.getListVoucherResponseAll();
    }

    @GetMapping("/vId={id}")
    VoucherResponse getVoucherById(@PathVariable("id") int vId) {
        return  voucherService.getVoucherByIdResponse(vId);
    }

    @GetMapping("/code")
    VoucherResponse getVoucherById(@RequestParam String code) {
        return  voucherService.getVoucherByCodeResponse(code);
    }

    @GetMapping("/search")
    List<VoucherResponse> searchVoucherByName(@RequestParam String name) {
        return  voucherService.searchVoucherByName(name);
    }
}
