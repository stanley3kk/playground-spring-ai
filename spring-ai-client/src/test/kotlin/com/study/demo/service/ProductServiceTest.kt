/**
 * ProductService 테스트.
 */
package com.study.demo.service

import com.study.demo.model.Product
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.junit.jupiter.MockitoExtension
import java.time.LocalDateTime

/**
 * ProductService 클래스에 대한 단위 테스트.
 */
@ExtendWith(MockitoExtension::class)
class ProductServiceTest {
    
    private lateinit var productService: ProductService
    
    @BeforeEach
    fun setUp() {
        productService = ProductService()
    }
    
    /**
     * 상품 생성 테스트.
     */
    @Test
    fun `상품을 생성하면 저장소에 추가되어야 한다`() {
        // given
        val product = Product(
            id = "test1",
            name = "테스트 상품",
            price = 10000.0,
            inventory = 5
        )
        
        // when
        val createdProduct = productService.createProduct(product)
        
        // then
        assertEquals(product.id, createdProduct.id)
        assertEquals(product.name, createdProduct.name)
        assertEquals(product.price, createdProduct.price)
        assertEquals(product.inventory, createdProduct.inventory)
        
        // 저장소에서 조회
        val retrievedProduct = productService.getProduct(product.id)
        assertNotNull(retrievedProduct)
        assertEquals(product.id, retrievedProduct?.id)
    }
    
    /**
     * 상품 조회 테스트.
     */
    @Test
    fun `존재하는 상품 ID로 조회하면 해당 상품을 반환해야 한다`() {
        // given
        val product = Product(
            id = "test2",
            name = "테스트 상품 2",
            price = 20000.0,
            inventory = 10
        )
        productService.createProduct(product)
        
        // when
        val retrievedProduct = productService.getProduct(product.id)
        
        // then
        assertNotNull(retrievedProduct)
        assertEquals(product.id, retrievedProduct?.id)
        assertEquals(product.name, retrievedProduct?.name)
        assertEquals(product.price, retrievedProduct?.price)
        assertEquals(product.inventory, retrievedProduct?.inventory)
    }
    
    /**
     * 존재하지 않는 상품 조회 테스트.
     */
    @Test
    fun `존재하지 않는 상품 ID로 조회하면 null을 반환해야 한다`() {
        // when
        val retrievedProduct = productService.getProduct("non-existent-id")
        
        // then
        assertNull(retrievedProduct)
    }
    
    /**
     * 모든 상품 조회 테스트.
     */
    @Test
    fun `모든 상품 조회 시 저장된 모든 상품을 반환해야 한다`() {
        // given
        productService = ProductService() // 새로운 인스턴스로 초기화
        
        val product1 = Product(
            id = "test3",
            name = "테스트 상품 3",
            price = 30000.0,
            inventory = 15
        )
        val product2 = Product(
            id = "test4",
            name = "테스트 상품 4",
            price = 40000.0,
            inventory = 20
        )
        
        productService.createProduct(product1)
        productService.createProduct(product2)
        
        // when
        val allProducts = productService.getAllProducts()
        
        // then
        assertEquals(2, allProducts.size)
        assertTrue(allProducts.any { it.id == product1.id })
        assertTrue(allProducts.any { it.id == product2.id })
    }
    
    /**
     * 재고 감소 테스트.
     */
    @Test
    fun `재고 감소 시 재고가 정상적으로 감소해야 한다`() {
        // given
        val initialInventory = 10
        val product = Product(
            id = "test5",
            name = "테스트 상품 5",
            price = 50000.0,
            inventory = initialInventory
        )
        productService.createProduct(product)
        
        val decreaseAmount = 3
        
        // when
        val updatedProduct = productService.decreaseInventory(product.id, decreaseAmount)
        
        // then
        assertNotNull(updatedProduct)
        assertEquals(initialInventory - decreaseAmount, updatedProduct?.inventory)
        
        // 저장소에서 조회하여 재확인
        val retrievedProduct = productService.getProduct(product.id)
        assertEquals(initialInventory - decreaseAmount, retrievedProduct?.inventory)
    }
    
    /**
     * 재고 부족 시 재고 감소 테스트.
     */
    @Test
    fun `재고보다 많은 수량을 감소시키려 하면 null을 반환해야 한다`() {
        // given
        val initialInventory = 5
        val product = Product(
            id = "test6",
            name = "테스트 상품 6",
            price = 60000.0,
            inventory = initialInventory
        )
        productService.createProduct(product)
        
        val decreaseAmount = 10 // 재고보다 많은 수량
        
        // when
        val updatedProduct = productService.decreaseInventory(product.id, decreaseAmount)
        
        // then
        assertNull(updatedProduct)
        
        // 재고가 변경되지 않았는지 확인
        val retrievedProduct = productService.getProduct(product.id)
        assertEquals(initialInventory, retrievedProduct?.inventory)
    }
    
    /**
     * 존재하지 않는 상품의 재고 감소 테스트.
     */
    @Test
    fun `존재하지 않는 상품의 재고를 감소시키려 하면 null을 반환해야 한다`() {
        // when
        val updatedProduct = productService.decreaseInventory("non-existent-id", 1)
        
        // then
        assertNull(updatedProduct)
    }
    
    /**
     * 샘플 상품 생성 테스트.
     */
    @Test
    fun `샘플 상품 생성 시 지정된 상품들이 생성되어야 한다`() {
        // given
        productService = ProductService() // 새로운 인스턴스로 초기화
        
        // when
        productService.createSampleProducts()
        
        // then
        val allProducts = productService.getAllProducts()
        assertEquals(3, allProducts.size)
        
        // 샘플 상품 ID 확인
        assertTrue(allProducts.any { it.id == "p1" })
        assertTrue(allProducts.any { it.id == "p2" })
        assertTrue(allProducts.any { it.id == "p3" })
        
        // 샘플 상품 이름 확인
        assertTrue(allProducts.any { it.name == "노트북" })
        assertTrue(allProducts.any { it.name == "스마트폰" })
        assertTrue(allProducts.any { it.name == "헤드폰" })
    }
}