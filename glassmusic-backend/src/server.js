const express = require("express");
const cors = require("cors");
require("dotenv").config();

const connectDB = require("./config/db");
const authRoutes = require("./routes/authRoutes");
const playlistRoutes = require("./routes/playlistRoutes");
const favoriteRoutes = require("./routes/favoriteRoutes");
const app = express();

app.use(cors());
app.use(express.json());

app.use("/api/auth", authRoutes);
app.use("/api/playlists", playlistRoutes);
app.use("/api/favorites", favoriteRoutes);
app.get("/", (req, res) => {
    res.json({
        message: "Welcome to GlassMusic API",
        status: "Backend is running"
    });
});

const PORT = process.env.PORT || 5000;
const protect = require("./middleware/authMiddleware");

app.get("/api/auth/me", protect, (req, res) => {
    res.json({
        message: "Authenticated successfully",
        user: {
            id: req.user._id,
            name: req.user.name,
            email: req.user.email
        }
    });
});
const startServer = async () => {
    try {
        await connectDB();

        app.listen(PORT, () => {
            console.log(`GlassMusic server running on port ${PORT}`);
        });
    } catch (error) {
        console.error("Server startup failed:", error.message);
        process.exit(1);
    }
};

startServer();
