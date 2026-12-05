const mongoose = require("mongoose");
const bcrypt = require("bcryptjs");

const userSchema = new mongoose.Schema({
    name: {
        type: String,
        required: true,
        trim: true
    },

    email: {
        type: String,
        required: true,
        unique: true,
        lowercase: true,
        trim: true
    },

    password: {
        type: String,
        required: true,
        minlength: 6,
        select: false
    },

    createdAt: {
        type: Date,
        default: Date.now
    },

    // FAVOURITES
    favorites: [
        {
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
        }
    ]

}, { timestamps: true });

// Hash password
userSchema.pre("save", async function () {
    if (!this.isModified("password")) return;

    this.password = await bcrypt.hash(this.password, 12);
});

// Compare password
userSchema.methods.comparePassword = async function (enteredPassword) {
    return await bcrypt.compare(enteredPassword, this.password);
};

module.exports = mongoose.model("User", userSchema);