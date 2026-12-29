#include "EmulationCore.h"
#include <stdexcept>
#include "AppConfig.h"
#include "PS2VM_Preferences.h"

using namespace we49;

namespace
{
	class CorePadHandler : public CPH_Generic
	{
	public:
		explicit CorePadHandler(InputState& input) : m_input(input) {}
		void Update(uint8* ram) override
		{
			for(uint32 i = 0; i < PS2::CControllerInfo::MAX_BUTTONS; i++)
			{
				float value = m_input.values[i].load(std::memory_order_relaxed);
				if(PS2::CControllerInfo::IsAxis(static_cast<PS2::CControllerInfo::BUTTON>(i)))
					SetAxisState(i, value);
				else
					SetButtonState(i, value > 0.5f);
			}
			CPH_Generic::Update(ram);
		}

	private:
		InputState& m_input;
	};
}

EmulationCore::~EmulationCore()
{
	if(!m_vm) return;
	m_vm->Pause();
	m_vm->DestroyPadHandler();
	m_vm->DestroySoundHandler();
	m_vm->DestroyGSHandler();
	m_vm->Destroy();
	delete m_vm;
}

void EmulationCore::initialize()
{
	if(m_vm) return;
	m_vm = new CPS2VM();
	m_vm->Initialize();
	m_vm->CreatePadHandler([this]() { return new CorePadHandler(m_input); });
}

void EmulationCore::setRenderer(const CGSHandler::FactoryFunction& factory)
{
	m_vm->Pause();
	m_vm->CreateGSHandler(factory);
	m_frameConnection = m_vm->GetGSHandler()->OnNewFrame.Connect([this](uint32 drawCalls) {
		m_frames++;
		m_drawCalls += drawCalls;
	});
}

void EmulationCore::releaseRenderer()
{
	if(!m_vm || !m_vm->GetGSHandler()) return;
	stop();
	m_frameConnection = CGSHandler::NewFrameEvent::Connection();
	m_vm->DestroySoundHandler();
	m_vm->DestroyGSHandler();
}

bool EmulationCore::saveState(unsigned int slot)
{
	if(!m_vm || m_discPath.empty()) return false;
	return m_vm->SaveState(m_vm->GenerateStatePath(slot)).get();
}

bool EmulationCore::loadState(unsigned int slot)
{
	if(!m_vm || m_discPath.empty()) return false;
	return m_vm->LoadState(m_vm->GenerateStatePath(slot)).get();
}

void EmulationCore::setAudio(const CSoundHandler::FactoryFunction& factory)
{
	m_audio = factory;
}

void EmulationCore::loadGame(const std::string& discPath)
{
	if(!m_vm || !m_vm->GetGSHandler()) throw std::runtime_error("Renderer is not ready.");
	m_discPath = discPath;
	reset();
}

void EmulationCore::reset()
{
	if(m_discPath.empty()) throw std::runtime_error("No disc loaded.");
	m_vm->Pause();
	CAppConfig::GetInstance().SetPreferencePath(PREF_PS2_CDROM0_PATH, m_discPath);
	m_vm->Reset();
	m_vm->ReloadSpuBlockCount();
	m_vm->ReloadFrameRateLimit();
	m_vm->DestroySoundHandler();
	if(m_audio) m_vm->CreateSoundHandler(m_audio);
	m_vm->m_ee->m_os->BootFromCDROM();
}

void EmulationCore::start() { resume(); }
void EmulationCore::resume() { if(m_vm && !m_discPath.empty()) m_vm->Resume(); }
void EmulationCore::pause() { if(m_vm) m_vm->Pause(); }

void EmulationCore::stop()
{
	if(!m_vm) return;
	m_vm->Pause();
	m_vm->Reset();
	m_discPath.clear();
}

void EmulationCore::setResolution(int factor)
{
	if(factor < 1) factor = 1;
	if(factor > 4) factor = 4;
	CAppConfig::GetInstance().SetPreferenceInteger("renderer.opengl.resfactor", factor);
	if(m_vm && m_vm->GetGSHandler()) m_vm->GetGSHandler()->NotifyPreferencesChanged();
}

void EmulationCore::setControllerInput(uint32_t button, float value)
{
	if(button < m_input.values.size()) m_input.values[button].store(value, std::memory_order_relaxed);
}

PerformanceStats EmulationCore::getPerformanceStats()
{
	PerformanceStats stats;
	stats.frames = m_frames.exchange(0);
	stats.drawCalls = m_drawCalls.exchange(0);
	return stats;
}
