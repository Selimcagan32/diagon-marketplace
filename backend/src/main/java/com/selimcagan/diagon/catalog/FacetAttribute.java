package com.selimcagan.diagon.catalog;

/**
 * Liste süzgeçlerinde seçenekleri sayılabilen ürün özellikleri. Kitaplarda marka yoktur;
 * yerine yazar ve yayınevi süzülür. Özellik adı sorguya bu listeden gider, istemciden gelen metin sorguya girmez.
 */
public enum FacetAttribute {
    MARKA("marka"),
    YAZAR("yazar"),
    YAYINEVI("yayinevi");

    private final String key;

    FacetAttribute(String key) {
        this.key = key;
    }

    /** Ürünün attributes alanındaki anahtar. */
    public String key() {
        return key;
    }
}
