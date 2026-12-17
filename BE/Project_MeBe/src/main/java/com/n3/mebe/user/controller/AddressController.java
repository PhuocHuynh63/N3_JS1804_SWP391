package com.n3.mebe.user.controller;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.user.dto.request.CreateAddressRequest;
import com.n3.mebe.user.dto.request.UpdateAddressRequest;
import com.n3.mebe.shared.dto.ResponseData;
import com.n3.mebe.user.dto.response.AddressResponse;
import com.n3.mebe.user.entity.Address;
import com.n3.mebe.user.service.IAddressService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/address")
@RequiredArgsConstructor
public class AddressController {

    private final IAddressService addressService;

    /**
     * Request from client
     *
     */

    @PostMapping("/create/{userId}")
    ResponseEntity<ResponseData> createAddress(
            @RequestBody CreateAddressRequest request,
            @PathVariable("userId") int userId) {
        boolean check = addressService.createAddress(userId, request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Address created successfully");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Address creation failed");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PutMapping("/update/{id}")
    ResponseEntity<ResponseData> updateAddress(@RequestBody UpdateAddressRequest request,
            @PathVariable("id") int addressId) {
        boolean check = addressService.updateAddress(addressId, request);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Address update successfully");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Address update failed");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @PutMapping("/update/default/{id}")
    ResponseEntity<ResponseData> updateDef(@PathVariable("id") int addressId, @RequestParam boolean defaultValue) {
        boolean check = addressService.updateDefault(addressId, defaultValue);
        ResponseData responseData = new ResponseData();
        if (check) {
            responseData.setDescription("Set default successfully");
            responseData.setSuccess(true);
            responseData.setStatus(200);
        } else {
            responseData.setDescription("Set default failed");
            responseData.setSuccess(false);
            responseData.setStatus(400);
        }
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    @DeleteMapping("/delete/{id}")
    ResponseEntity<ResponseData> deleteAddress(@PathVariable("id") int addressId) {
        addressService.deleteAddress(addressId);
        ResponseData responseData = new ResponseData();
        responseData.setDescription("Address delete successfully");
        responseData.setSuccess(true);
        responseData.setStatus(200);
        return ResponseEntity.status(responseData.getStatus()).body(responseData);
    }

    /**
     * Response to client
     *
     */

    @GetMapping("/list/{userId}")
    List<AddressResponse> getAddressByUserId(@PathVariable("userId") int id) {
        return addressService.getAddressesUser(id);
    }
}
