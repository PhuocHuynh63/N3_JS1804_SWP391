package com.n3.mebe.user.service.impl;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.user.dto.request.CreateAddressRequest;
import com.n3.mebe.user.dto.request.UpdateAddressRequest;
import com.n3.mebe.user.dto.response.AddressResponse;
import com.n3.mebe.user.entity.Address;
import com.n3.mebe.user.entity.User;

import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.user.mapper.AddressMapper;
import com.n3.mebe.user.repository.IAddressRepository;

import com.n3.mebe.user.repository.IUserRepository;
import com.n3.mebe.user.service.IAddressService;
import org.springframework.stereotype.Service;

import java.util.List;
@Service
@RequiredArgsConstructor
public class AddressService implements IAddressService {

    private final IAddressRepository addressRepository;
    private final IUserRepository userRepository;

    private final AddressMapper addressMapper;

    @Override
    public boolean createAddress(int id,CreateAddressRequest request) {

        // lấy user dựa vào id của user
        User user = userRepository.findById(id)
                .orElseThrow( () -> new AppException(ErrorCode.NO_USER_EXIST));
        List<Address> addresses = user.getListAddress();
        for (Address address : addresses) {
            if (address.getAddress().equals(request.getAddress())) {
                throw new AppException(ErrorCode.ADDRESS_EXIST);
            }
        }

        Address address = new Address();

        address.setUser(user);
        address.setDefault(request.isDefault());
        address.setTitle(request.getTitle());
        address.setAddress(request.getAddress());
        addressRepository.save(address);

        return true;
    }

    @Override
    public boolean updateAddress(int addressId, UpdateAddressRequest request) {
        boolean result = false;
        // Lấy ra địa chỉ dựa vào Id của địa chỉ
        Address address = addressRepository.findById(addressId)
                .orElseThrow( () -> new AppException(ErrorCode.ADDRESS_NO_EXIST));

        List<Address> addresses = address.getUser().getListAddress();
        for (Address address1 : addresses) {
            if (address.getAddress().equals(request.getAddress())) {
                throw new AppException(ErrorCode.ADDRESS_EXIST);
            }
        }
        if (!request.getAddress().equals(address.getAddress())){
            address.setTitle(request.getTitle());
            address.setAddress(request.getAddress());
            addressRepository.save(address);
            result = true;
        }
        return result;
    }

    @Override
    public boolean updateDefault(int addressId, boolean defaultValue) {
        boolean result = false;
        // Lấy ra địa chỉ dựa vào Id của địa chỉ
        Address address = addressRepository.findById(addressId)
                .orElseThrow( () -> new AppException(ErrorCode.ADDRESS_NO_EXIST));
        if (address.isDefault() != defaultValue){
            address.setDefault(defaultValue);
            addressRepository.save(address);
            result = true;
        }
        return result;
    }

    @Override
    public void deleteAddress(int addressId) {
        addressRepository.deleteAddressById(addressId);
    }

    @Override
    public List<AddressResponse> getAddressesUser(int userId) {
        return addressMapper.toAddressResponseList(addressRepository.findByUserUserId(userId));
    }
}
