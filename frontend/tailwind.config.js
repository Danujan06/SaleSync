/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        ink: "#102038",
        mist: "#eef4ff",
        accent: "#4f7cff",
        accentSoft: "#8db3ff",
        blush: "#d7e4ff",
        sand: "#dfe9ff",
        cocoa: "#2f4970",
        plum: "#5c78c7",
        cream: "#f7faff"
      }
    }
  },
  plugins: []
};

