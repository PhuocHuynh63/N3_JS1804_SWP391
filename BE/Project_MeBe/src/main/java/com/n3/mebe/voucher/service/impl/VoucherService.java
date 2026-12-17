package com.n3.mebe.voucher.service.impl;

import lombok.RequiredArgsConstructor;

import com.n3.mebe.voucher.dto.request.VoucherRequest;
import com.n3.mebe.voucher.dto.response.VoucherResponse;
import com.n3.mebe.voucher.entity.Voucher;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.voucher.mapper.VoucherMapper;
import com.n3.mebe.order.repository.IOrderRepository;
import com.n3.mebe.voucher.repository.IVoucherRepository;
import com.n3.mebe.voucher.service.IVoucherService;
import com.n3.mebe.shared.util.DataUtils;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VoucherService implements IVoucherService {

    private final IVoucherRepository voucherRepository;

    private final IOrderRepository orderRepository;

    private final VoucherMapper voucherMapper;

    @Override
    public Voucher getVoucherById(int id) {
        return voucherRepository.findById(id)
                .orElseThrow(()-> new AppException(ErrorCode.VOUCHER_NO_EXIST));
    }

    @Override
    public Voucher getVoucherByCode(String code) {
        Voucher voucher = voucherRepository.findByVoucherCode(code);
        if(voucher != null){
            return voucher;
        }else {
            throw new AppException(ErrorCode.VOUCHER_CODE_NO_EXIST);
        }
    }

    @Override
    public boolean checkUsedVoucher(String code, int userId) {
        boolean check = orderRepository.existsByVoucherVoucherCodeAndUserUserId(code, userId);
        if (check){
            throw new AppException(ErrorCode.VOUCHER_USED);
        }else
            return check;
    }

    @Override
    public boolean createVoucher(VoucherRequest request) {
        Voucher voucher = new Voucher();

        //Nếu code bằng null thì tự tạo mã rồi add vào request để save
        if(request.getCode() == null){
            String code;
            do {
                code = DataUtils.generateCode(10);
            } while (voucherRepository.existsByVoucherCode(code));
            request.setCode(code);
        }else {
            if(voucherRepository.existsByVoucherCode(request.getCode())){
                throw new AppException(ErrorCode.VOUCHER_CODE_EXIST);
            }
        }
        voucher.setVoucherCode(request.getCode());
        voucher.setDiscountType(request.getDiscountType());
        voucher.setDiscountValue(request.getDiscountValue());
        voucher.setCost(request.getCost());
        voucher.setQuantity(request.getQuantity());
        voucher.setMinimumApply(request.getMinimumApply());
        voucher.setMaxDiscount(request.getMaxDiscount());
        voucher.setActive(request.isActive());
        voucher.setPublic(request.isPublic());
        voucher.setStartDate(request.getStartDate());
        voucher.setEndDate(request.getEndDate());
        Date now = new Date();
        voucher.setCreateAt(now);
        voucher.setUpdateAt(now);
        voucherRepository.save(voucher);
        return true;
    }

    @Override
    public boolean updateVoucher(int id, VoucherRequest request) {
        Voucher voucher = getVoucherById(id);
        boolean check = false;

        if(voucher != null){
            //Nếu code bằng null thì tự tạo mã rồi add vào request để save
            if(request.getCode() == null){
                String code;
                do {
                    code = DataUtils.generateCode(10);
                } while (voucherRepository.existsByVoucherCode(code));
                request.setCode(code);
            }else {
                if(voucherRepository.existsByVoucherCode(request.getCode())){
                    throw new AppException(ErrorCode.VOUCHER_CODE_EXIST);
                }
            }
            voucher.setVoucherCode(request.getCode());
            voucher.setDiscountType(request.getDiscountType());
            voucher.setDiscountValue(request.getDiscountValue());
            voucher.setCost(request.getCost());
            voucher.setQuantity(request.getQuantity());
            voucher.setMinimumApply(request.getMinimumApply());
            voucher.setMaxDiscount(request.getMaxDiscount());
            voucher.setActive(request.isActive());
            voucher.setPublic(request.isPublic());
            voucher.setStartDate(request.getStartDate());
            voucher.setEndDate(request.getEndDate());
            Date now = new Date();
            voucher.setCreateAt(now);
            voucher.setUpdateAt(now);
            voucherRepository.save(voucher);
            check = true;
        }
        return check;
    }

    @Override
    public boolean setActive(int id, boolean status) {
        boolean check = false;
        Voucher voucher = getVoucherById(id);
        if(voucher != null){
            voucher.setActive(status);
            Date now = new Date();
            voucher.setUpdateAt(now);
            voucherRepository.save(voucher);
            check = true;
        }
        return check;
    }

    @Override
    public boolean setPublic(int id, boolean status) {
        boolean check = false;
        Voucher voucher = getVoucherById(id);
        if(voucher != null){
            voucher.setPublic(status);
            Date now = new Date();
            voucher.setUpdateAt(now);
            voucherRepository.save(voucher);
            check = true;
        }
        return check;
    }

    @Override
    public void deleteVoucher(int id) {
        voucherRepository.deleteById(id);
    }

    /**
     *  Response from Client
     *
     */

    @Override
    public VoucherResponse getVoucherByIdResponse(int id) {
        return voucherMapper.toResponse(getVoucherById(id));
    }

    @Override
    public VoucherResponse getVoucherByCodeResponse(String code) {
        return voucherMapper.toResponse(getVoucherByCode(code));
    }

    @Override
    public List<VoucherResponse> searchVoucherByName(String name) {
        return voucherMapper.toResponseList(voucherRepository.searchByName(name));
    }

    @Override
    public List<VoucherResponse> getListVoucherResponseAll() {
        return voucherMapper.toResponseList(voucherRepository.findAll());
    }
}
