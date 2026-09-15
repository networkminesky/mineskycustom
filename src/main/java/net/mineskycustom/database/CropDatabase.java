package net.mineskycustom.database;

import net.mineskycustom.MineSkyCustom;

import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CropDatabase {

    private static CropDatabase instance;
    private Connection connection;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "MineSkyCustom-DBPool");
        t.setDaemon(true);
        return t;
    });

    public record CropData(String world, int x, int y, int z, String cropId, int stage) {
        public int chunkX() {
            return x >> 4;
        }

        public int chunkZ() {
            return z >> 4;
        }

        public CropData withStage(int newStage) {
            return new CropData(world, x, y, z, cropId, newStage);
        }
    }

    public record CropPos(String world, int x, int y, int z) {}

    public static CropDatabase getInstance() {
        if (instance == null) {
            instance = new CropDatabase();
        }
        return instance;
    }

    public void init() {
        try {
            File dbFile = new File(MineSkyCustom.getInstance().getDataFolder(), "crops.db");
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());

            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA journal_mode = WAL;");
                stmt.execute("PRAGMA synchronous = NORMAL;");
                stmt.execute("CREATE TABLE IF NOT EXISTS custom_crops (" +
                        "world TEXT NOT NULL, " +
                        "x INT NOT NULL, " +
                        "y INT NOT NULL, " +
                        "z INT NOT NULL, " +
                        "crop_id TEXT NOT NULL, " +
                        "stage INT NOT NULL, " +
                        "chunk_x INT NOT NULL, " +
                        "chunk_z INT NOT NULL, " +
                        "PRIMARY KEY (world, x, y, z)" +
                        ");");
                stmt.execute("CREATE INDEX IF NOT EXISTS idx_crops_chunk ON custom_crops (world, chunk_x, chunk_z);");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public List<CropData> loadAllCrops() {
        List<CropData> list = new ArrayList<>();
        String sql = "SELECT world, x, y, z, crop_id, stage FROM custom_crops;";
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new CropData(
                        rs.getString("world"),
                        rs.getInt("x"),
                        rs.getInt("y"),
                        rs.getInt("z"),
                        rs.getString("crop_id"),
                        rs.getInt("stage")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public void saveCropAsync(CropData data) {
        executor.execute(() -> {
            String sql = "INSERT INTO custom_crops (world, x, y, z, crop_id, stage, chunk_x, chunk_z) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?) " +
                    "ON CONFLICT(world, x, y, z) DO UPDATE SET stage = excluded.stage;";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, data.world());
                ps.setInt(2, data.x());
                ps.setInt(3, data.y());
                ps.setInt(4, data.z());
                ps.setString(5, data.cropId());
                ps.setInt(6, data.stage());
                ps.setInt(7, data.chunkX());
                ps.setInt(8, data.chunkZ());
                ps.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        });
    }

    public void deleteCropAsync(String world, int x, int y, int z) {
        executor.execute(() -> {
            String sql = "DELETE FROM custom_crops WHERE world = ? AND x = ? AND y = ? AND z = ?;";
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, world);
                ps.setInt(2, x);
                ps.setInt(3, y);
                ps.setInt(4, z);
                ps.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        });
    }

    public void close() {
        executor.shutdown();
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}