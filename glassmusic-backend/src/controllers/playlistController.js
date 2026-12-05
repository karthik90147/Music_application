

const Playlist = require("../models/Playlist");

// CREATE PLAYLIST
const createPlaylist = async (req, res) => {
    try {
        const { name, description } = req.body;

        if (!name || !name.trim()) {
            return res.status(400).json({
                message: "Playlist name is required"
            });
        }

        const playlist = await Playlist.create({
            user: req.user._id,
            name: name.trim(),
            description: description || "",
            songs: []
        });

        res.status(201).json({
            message: "Playlist created successfully",
            playlist
        });

    } catch (error) {
        res.status(500).json({
            message: "Failed to create playlist",
            error: error.message
        });
    }
};

// GET ALL USER PLAYLISTS
const getPlaylists = async (req, res) => {
    try {
        const playlists = await Playlist.find({
            user: req.user._id
        }).sort({ createdAt: -1 });

        res.json({
            count: playlists.length,
            playlists
        });

    } catch (error) {
        res.status(500).json({
            message: "Failed to fetch playlists",
            error: error.message
        });
    }
};

// GET SINGLE PLAYLIST
const getPlaylistById = async (req, res) => {
    try {
        const playlist = await Playlist.findOne({
            _id: req.params.id,
            user: req.user._id
        });

        if (!playlist) {
            return res.status(404).json({
                message: "Playlist not found"
            });
        }

        res.json({ playlist });

    } catch (error) {
        res.status(400).json({
            message: "Invalid playlist ID"
        });
    }
};

// UPDATE PLAYLIST DETAILS
const updatePlaylist = async (req, res) => {
    try {
        const { name, description } = req.body;

        const playlist = await Playlist.findOne({
            _id: req.params.id,
            user: req.user._id
        });

        if (!playlist) {
            return res.status(404).json({
                message: "Playlist not found"
            });
        }

        if (name !== undefined) {
            if (!name.trim()) {
                return res.status(400).json({
                    message: "Playlist name cannot be empty"
                });
            }
            playlist.name = name.trim();
        }

        if (description !== undefined) {
            playlist.description = description;
        }

        await playlist.save();

        res.json({
            message: "Playlist updated successfully",
            playlist
        });

    } catch (error) {
        res.status(400).json({
            message: "Failed to update playlist",
            error: error.message
        });
    }
};

// DELETE PLAYLIST
const deletePlaylist = async (req, res) => {
    try {
        const playlist = await Playlist.findOneAndDelete({
            _id: req.params.id,
            user: req.user._id
        });

        if (!playlist) {
            return res.status(404).json({
                message: "Playlist not found"
            });
        }

        res.json({
            message: "Playlist deleted successfully"
        });

    } catch (error) {
        res.status(400).json({
            message: "Failed to delete playlist",
            error: error.message
        });
    }
};

// ADD SONG TO PLAYLIST
const addSongToPlaylist = async (req, res) => {
    try {
        const { songId, title, artist, album, artworkUrl, provider } = req.body;

        if (!songId || !title) {
            return res.status(400).json({
                message: "Song ID and title are required"
            });
        }

        const playlist = await Playlist.findOne({
            _id: req.params.id,
            user: req.user._id
        });

        if (!playlist) {
            return res.status(404).json({
                message: "Playlist not found"
            });
        }

        const alreadyExists = playlist.songs.some(
            song => song.songId === songId &&
                    song.provider === (provider || "local")
        );

        if (alreadyExists) {
            return res.status(409).json({
                message: "Song already exists in this playlist"
            });
        }

        playlist.songs.push({
            songId,
            title,
            artist,
            album,
            artworkUrl,
            provider: provider || "local"
        });

        await playlist.save();

        res.json({
            message: "Song added successfully",
            playlist
        });

    } catch (error) {
        res.status(400).json({
            message: "Failed to add song",
            error: error.message
        });
    }
};

// REMOVE SONG FROM PLAYLIST
const removeSongFromPlaylist = async (req, res) => {
    try {
        const { songId } = req.params;
        const { provider = "local" } = req.body;

        const playlist = await Playlist.findOne({
            _id: req.params.id,
            user: req.user._id
        });

        if (!playlist) {
            return res.status(404).json({
                message: "Playlist not found"
            });
        }

        const originalLength = playlist.songs.length;

        playlist.songs = playlist.songs.filter(
            song => !(
                song.songId === songId &&
                song.provider === provider
            )
        );

        if (playlist.songs.length === originalLength) {
            return res.status(404).json({
                message: "Song not found in playlist"
            });
        }

        await playlist.save();

        res.json({
            message: "Song removed successfully",
            playlist
        });

    } catch (error) {
        res.status(400).json({
            message: "Failed to remove song",
            error: error.message
        });
    }
};

module.exports = {
    createPlaylist,
    getPlaylists,
    getPlaylistById,
    updatePlaylist,
    deletePlaylist,
    addSongToPlaylist,
    removeSongFromPlaylist
};
