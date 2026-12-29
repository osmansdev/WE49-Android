#pragma once
// Platform-independent wrapper over the Play! VM. Call from one controller thread (the Android UI thread).
#include <array>
#include <atomic>
#include <string>
#include "PS2VM.h"
#include "PH_Generic.h"
#include "gs/GSHandler.h"

namespace we49
{
	struct PerformanceStats
	{
		uint32_t frames = 0;    // GS frames since the previous call
		uint32_t drawCalls = 0; // draw calls since the previous call
	};

	// Lock-free hand-off: the UI thread writes atomics, the emulation thread reads them.
	struct InputState
	{
		std::array<std::atomic<float>, PS2::CControllerInfo::MAX_BUTTONS> values{};
	};

	class EmulationCore
	{
	public:
		~EmulationCore();
		void initialize();
		void setRenderer(const CGSHandler::FactoryFunction&); // before loadGame()
		void releaseRenderer();                                // stops the game first
		bool saveState(unsigned int slot);
		bool loadState(unsigned int slot);
		void setAudio(const CSoundHandler::FactoryFunction&); // empty = muted
		void loadGame(const std::string& discPath);            // throws std::runtime_error
		void start();
		void pause();
		void resume();
		void stop();
		void reset(); // reboots the loaded disc and leaves it paused
		void setResolution(int factor); // OpenGL ES renderer only
		void setControllerInput(uint32_t button, float value);
		PerformanceStats getPerformanceStats();
		CPS2VM* vm() { return m_vm; }

	private:
		CPS2VM* m_vm = nullptr;
		InputState m_input;
		std::string m_discPath;
		CSoundHandler::FactoryFunction m_audio;
		std::atomic<uint32_t> m_frames{0};
		std::atomic<uint32_t> m_drawCalls{0};
		CGSHandler::NewFrameEvent::Connection m_frameConnection;
	};
}
