package com.n3.mebe.catalog.service.impl;

import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import com.n3.mebe.order.dto.request.OrderDetailsRequest;
import com.n3.mebe.catalog.dto.request.ProductRequest;
import com.n3.mebe.catalog.dto.response.ProductResponse;
import com.n3.mebe.catalog.entity.Product;
import com.n3.mebe.catalog.entity.ProductStatus;
import com.n3.mebe.wishlist.entity.WishListStatus;
import com.n3.mebe.catalog.entity.SubCategory;
import com.n3.mebe.wishlist.entity.WishList;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.catalog.repository.IProductRepository;
import com.n3.mebe.catalog.repository.ISubCategoryRepository;
import com.n3.mebe.catalog.mapper.ProductMapper;
import com.n3.mebe.wishlist.repository.IWishListRepository;
import com.n3.mebe.shared.storage.service.ICloudinaryService;
import com.n3.mebe.catalog.service.IProductService;
import com.n3.mebe.notification.service.impl.SendMailService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Date;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService implements IProductService {

    private final IProductRepository productRepository;

    private final ICloudinaryService cloudinaryService;

    private final ISubCategoryRepository subCategoryRepository;

    private final IWishListRepository wishListRepository;

    private final SendMailService sendMailService;

    private final ProductMapper productMapper;

    public void sendEmailWishListDone(int productId) {
        List<WishList> wishLists = wishListRepository.findWishListsByProduct(productId, WishListStatus.WAITING);
        for (WishList wishList : wishLists) {

            wishList.setStatus(WishListStatus.AVAILABLE);
            //gửi mail thông báo đã có hàng
            wishList.setUpdatedAt(new Date());
            wishListRepository.save(wishList);
            sendMailService.createSendEmailWishListNotifications(wishList);
        }
    }

    public boolean reduceProductQuantity(int quantity, int prId) throws AppException {
        Product product = getProductById(prId);
        int updateQuantity = product.getQuantity() - quantity;

        if (updateQuantity < 0) {
            return false;
        }else if (updateQuantity == 0){
            product.setStatus(ProductStatus.OUT_OF_STOCK);
        }
        product.setQuantity(updateQuantity);
        productRepository.save(product);
        return true;
    }

    public boolean reduceProductQuantityList(List<OrderDetailsRequest> items) {
        boolean check = true;
        for (OrderDetailsRequest item : items) {
            Product product = getProductById(item.getProductId());
            //trừ số lượng trong product
            check = reduceProductQuantity(item.getQuantity(), product.getProductId());
            if(!check){
                return check;
            }
        }
        return check ;
    }

    public void increaseProductQuantity(int quantity, int prId) throws AppException {
        Product product = getProductById(prId);
        int updateQuantity = product.getQuantity() + quantity;
        if (product.getStatus() == ProductStatus.OUT_OF_STOCK && updateQuantity > 0) {
            product.setStatus(ProductStatus.IN_STOCK);
        }

        product.setQuantity(updateQuantity);
        productRepository.save(product);
    }

    public void increaseProductQuantityList(List<OrderDetailsRequest> items) {
        for (OrderDetailsRequest item : items) {
            Product product = getProductById(item.getProductId());
            //trừ số lượng trong product
            increaseProductQuantity(item.getQuantity(), product.getProductId());
        }
    }

    @Override
    public boolean createProduct(MultipartFile file, ProductRequest request) {
        boolean isInsertedSuccess = false;
        try {
            String folder = "Product";
            String imageUrl = cloudinaryService.saveFileToFolder(file, folder);
            if (imageUrl != null) {
                Product product = new Product();
                product.setImages(imageUrl);

                SubCategory subCategory = subCategoryRepository.findBySubCateId(request.getSubCategoryId());
                product.setSubCategory(subCategory);

                productMapper.applyRequestToProduct(request, product, true);

                Date now = new Date();
                product.setCreateAt(now);
                product.setUpdateAt(now);

                productRepository.save(product);
                isInsertedSuccess = true;
            }
        } catch (Exception e) {
            log.error("Lỗi thêm sản phẩm", e);
        }
        return isInsertedSuccess;
    }

    @Override
    public boolean updateProduct(int id, MultipartFile file, ProductRequest request) {
        Product product = productRepository.findById(id).
                orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NO_EXIST));
        boolean isInsertedSuccess = false;
        try {
            String folder = "Product";

            String imageUrl = null;
            if(file != null){
                imageUrl = cloudinaryService.saveFileToFolder(file, folder);
            }
            if (imageUrl != null) {
                product.setImages(imageUrl);
            }

            SubCategory subCategory = subCategoryRepository.findBySubCateId(request.getSubCategoryId());
            product.setSubCategory(subCategory);

            productMapper.applyRequestToProduct(request, product, false);

            Date now = new Date();
            product.setCreateAt(now);
            product.setUpdateAt(now);

            //gửi mail báo có hàng cho người dùng đặt trước
            if (product.getStatus() == ProductStatus.OUT_OF_STOCK && request.getQuantity() != 0) {
                sendEmailWishListDone(product.getProductId());
            }
            //set status này thành còn hàng sau khi cập nhập
            product.setStatus(request.getStatus());
            productRepository.save(product);
            isInsertedSuccess = true;

        } catch (Exception e) {
            log.error("Lỗi cập nhật sản phẩm id={}", id, e);
        }
        return isInsertedSuccess;
    }

    @Override
    public boolean setStatus(int prId, ProductStatus status) {

        Product product = getProductById(prId);
        product.setStatus(status);
        product.setUpdateAt(new Date());
        productRepository.save(product);
        return true;
    }

    @Override
    public void deleteProduct(int id) {
        Product product = getProductById(id);
        product.setStatus(ProductStatus.DISCONTINUED);
        product.setUpdateAt(new Date());
        productRepository.save(product);
    }

    @Override
    public void deleteProductReal(int id) {
        productRepository.deleteById(id);
    }

    @Scheduled(cron = "0 0 0 * * ?", zone = "Asia/Ho_Chi_Minh") // Chạy hàng ngày vào lúc nửa đêm
    @Transactional // job chạy ngoài HTTP request -> không có OSIV, cần transaction để lazy-load
    public void updateProductStatus() {
        Date currentDate = new Date();
        List<Product> productList = productRepository.findAllByOrderByQuantityOut();
        for (Product product : productList) {
            product.setStatus(ProductStatus.OUT_OF_STOCK);
            product.setUpdateAt(currentDate);
            productRepository.save(product);
        }
    }

    @Override
    public List<ProductResponse> getListProduct() {
        return productMapper.toResponseList(productRepository.findAll());
    }

    @Override
    public Product getProductById(int id) {
        return productRepository.findById(id).orElseThrow( () -> new AppException(ErrorCode.PRODUCT_NO_EXIST));
    }

    @Override
    public ProductResponse getProductByIdResponse(int id) {
        Product product = getProductById(id);

        return productMapper.toResponse(product);
    }

    @Override
    public List<ProductResponse> getProductResponseList(String slug) {
        return productMapper.toResponseList(productRepository.findBySubCategorySlug(slug));
    }

    @Override
    public List<ProductResponse> getListProductByName(String name) {
        List<Product> productList = productRepository.findProductByName(name);

        if(productList == null) {
            throw new AppException(ErrorCode.PRODUCT_NO_EXIST);
        }

        return productMapper.toResponseList(productList);
    }

    @Override
    public List<ProductResponse> getListProductCreatedAtDesc() {
        return productMapper.toResponseList(productRepository.findAllProductByCreatedAtDesc());
    }

    @Override
    public List<ProductResponse> getListProductCreatedAtAsc() {
        return productMapper.toResponseList(productRepository.findAllProductByCreatedAtAsc());
    }

    @Override
    public List<ProductResponse> getListProductByPriceDesc() {
        return productMapper.toResponseList(productRepository.findAllProductByPriceDesc());
    }

    @Override
    public List<ProductResponse> getListProductByPriceAsc() {
        return productMapper.toResponseList(productRepository.findAllProductByPriceAsc());
    }

    @Override
    public List<ProductResponse> sortProductByPriceMinToMax(BigDecimal min, BigDecimal max) {
        return productMapper.toResponseList(productRepository.sortProductByPriceMinToMax(min, max));
    }

    @Override
    public List<ProductResponse> sortProductByAToZ() {
        return productMapper.toResponseList(productRepository.findAllByOrderByNameAsc());
    }

    @Override
    public List<ProductResponse> sortProductByZToA() {
        return productMapper.toResponseList(productRepository.findAllByOrderByNameDesc());
    }

    @Override
    public List<ProductResponse> getProductBestSeller() {
        return productMapper.toResponseList(productRepository.findAllByOrderByTotalSoldDesc());
    }
}
