package com.amap.api.maps.model;
public interface TileProvider {
    Tile NO_TILE = new Tile(-1, -1, null);
    Tile getTile(int x, int y, int zoom);
    int getTileHeight();
    int getTileWidth();
}
