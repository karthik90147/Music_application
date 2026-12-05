
const User = require("../models/User");

// GET ALL FAVOURITES
const getFavorites = async (req, res) => {
    try {
        const user = await User.findById(req.user._id);

        res.json({
            count: user.favorites.length,
            favorites: user.favorites
        });
    } catch (error) {
        res.status(500).json({
            message: "Failed to fetch favourites"
        });
    }
};

// ADD FAVOURITE
const addFavorite = async (req, res) => {
    try {
        const {
            songId,
            title,
            artist,
            album,
            artworkUrl,
            provider
        } = req.body;

        if (!songId || !title) {
            return res.status(400).json({
                message: "Song ID and title are required"
            });
        }

        const user = await User.findById(req.user._id);

        const songProvider = provider || "local";

        const exists = user.favorites.some(
            song =>
                song.songId === songId &&
                song.provider === songProvider
        );

        if (exists) {
            return res.status(409).json({
                message: "Song is already in favourites"
            });
        }

        user.favorites.push({
            songId,
            title,
            artist,
            album,
            artworkUrl,
            provider: songProvider
        });

        await user.save();

        res.status(201).json({
            message: "Added to favourites",
            favorites: user.favorites
        });

    } catch (error) {
        res.status(500).json({
            message: "Failed to add favourite",
            error: error.message
        });
    }
};

// REMOVE FAVOURITE
const removeFavorite = async (req, res) => {
    try {
        const { songId } = req.params;
        const provider = req.query.provider || "local";

        const user = await User.findById(req.user._id);

        const originalLength = user.favorites.length;

        user.favorites = user.favorites.filter(
            song =>
                !(
                    song.songId === songId &&
                    song.provider === provider
                )
        );

        if (user.favorites.length === originalLength) {
            return res.status(404).json({
                message: "Favourite song not found"
            });
        }

        await user.save();

        res.json({
            message: "Removed from favourites",
            favorites: user.favorites
        });

    } catch (error) {
        res.status(500).json({
            message: "Failed to remove favourite",
            error: error.message
        });
    }
};

module.exports = {
    getFavorites,
    addFavorite,
    removeFavorite
};
