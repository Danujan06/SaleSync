/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        ink: "#101828",
        mist: "#f5f7fb",
        accent: "#1570ef",
        success: "#079455"
      }
    }
  },
  plugins: []
};

