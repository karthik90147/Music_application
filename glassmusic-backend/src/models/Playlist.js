
const mongoose = require("mongoose");

const playlistSongSchema = new mongoose.Schema({
    songId: {
        type: String,
        required: true
    },
    title: {
        type: String,
        required: true
    },
    artist: {
        type: String,
        default: "Unknown Artist"
    },
    album: {
        type: String,
        default: ""
    },
    artworkUrl: {
        type: String,
        default: ""
    },
    provider: {
        type: String,
        enum: ["local", "spotify", "jiosaavn"],
        default: "local"
    }
}, { _id: false });

const playlistSchema = new mongoose.Schema({
    user: {
        type: mongoose.Schema.Types.ObjectId,
        ref: "User",
        required: true
    },

    name: {
        type: String,
        required: true,
        trim: true
    },

    description: {
        type: String,
        default: ""
    },

    songs: [playlistSongSchema]

}, { timestamps: true });

module.exports = mongoose.model("Playlist", playlistSchema);
