package com.invenplay.demo.Repositorio;

import com.invenplay.demo.BD.ProductoBarcodeCache;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RepositorioProductoBarcodeCache
        extends JpaRepository<ProductoBarcodeCache, String> {
}
