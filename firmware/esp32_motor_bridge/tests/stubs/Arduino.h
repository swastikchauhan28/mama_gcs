#pragma once
#include <cstddef>
#include <cstdint>
#include <deque>

constexpr int OUTPUT = 1;
constexpr int LOW = 0;
constexpr int HIGH = 1;

unsigned long millis();
void delay(unsigned long ms);
void pinMode(int pin, int mode);
void digitalWrite(int pin, int value);
void ledcSetup(int channel, int frequency, int resolution);
void ledcAttachPin(int pin, int channel);
void ledcWrite(int channel, int duty);
long map(long value, long fromLow, long fromHigh, long toLow, long toHigh);

template <typename T>
T constrain(T value, T low, T high) {
    return value < low ? low : (value > high ? high : value);
}

class FakeSerial {
public:
    void begin(unsigned long) {}
    int available() const { return static_cast<int>(input_.size()); }
    int read() {
        const int value = input_.front();
        input_.pop_front();
        return value;
    }
    std::size_t write(const uint8_t*, std::size_t length) { return length; }
    void push(uint8_t value) { input_.push_back(value); }
    void clear() { input_.clear(); }
private:
    std::deque<uint8_t> input_;
};
extern FakeSerial Serial;
