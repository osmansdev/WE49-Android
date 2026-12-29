// Host test: inspects synthetic discs and boots a hand-assembled ELF on the real Play! EE core.
// usage: core_test good.iso bad1 [bad2 ...]
#include <chrono>
#include <cstdio>
#include <cstring>
#include <fcntl.h>
#include <thread>
#include <unistd.h>
#include "Compatibility/IsoInspector.h"
#include "Core/EmulationCore.h"
#include "gs/GSH_Null.h"

static int failures = 0;
#define CHECK(x) do { bool ok = (x); printf("%s %s\n", ok ? "PASS" : "FAIL", #x); if(!ok) failures++; } while(0)

static we49::IsoInfo inspect(const char* path)
{
	int fd = open(path, O_RDONLY);
	auto info = we49::inspectIso(fd);
	if(fd >= 0) close(fd);
	return info;
}

int main(int argc, char** argv)
{
	if(argc < 2) return 2;
	auto good = inspect(argv[1]);
	printf("good: valid=%d serial=%s boot=%s size=%llu %s\n", good.valid, good.serial.c_str(), good.bootPath.c_str(),
	       (unsigned long long)good.fileSize, good.error.c_str());
	CHECK(good.valid);
	CHECK(good.serial == "TEST-00001");
	for(int i = 2; i < argc; i++)
	{
		auto bad = inspect(argv[i]);
		printf("     %s -> %s\n", argv[i], bad.error.c_str());
		CHECK(!bad.valid && !bad.error.empty());
	}

	we49::EmulationCore core;
	core.initialize();
	core.setRenderer(CGSH_Null::GetFactoryFunction());
	core.loadGame(argv[1]);
	auto word = [&core](uint32_t address) {
		uint32_t value;
		memcpy(&value, core.vm()->m_ee->m_ram + address, 4);
		return value;
	};
	auto run = [&core]() {
		std::this_thread::sleep_for(std::chrono::milliseconds(300));
		core.pause();
	};
	core.start();
	run();
	CHECK(word(0x00200000) == 0x57453439); // the guest ELF wrote this
	uint32_t first = word(0x00200004);
	core.resume();
	run();
	CHECK(word(0x00200004) != first); // guest loop keeps executing after resume
	uint32_t paused = word(0x00200004);
	std::this_thread::sleep_for(std::chrono::milliseconds(100));
	CHECK(word(0x00200004) == paused);
	CHECK(core.saveState(0));
	uint32_t saved = word(0x00200004);
	core.resume();
	run();
	CHECK(word(0x00200004) != saved);
	CHECK(core.loadState(0));
	CHECK(word(0x00200004) == saved);
	core.reset();
	CHECK(word(0x00200000) == 0); // RAM cleared by reset
	core.releaseRenderer();
	core.setRenderer(CGSH_Null::GetFactoryFunction()); // a second session in the same process
	core.loadGame(argv[1]);
	core.start();
	run();
	CHECK(word(0x00200000) == 0x57453439);
	core.releaseRenderer();

	auto big = inspect("big.iso"); // boot ELF stored beyond the 4 GiB mark
	printf("big: size=%llu %s\n", (unsigned long long)big.fileSize, big.error.c_str());
	CHECK(big.valid && big.fileSize > 0x100000000ULL);
	printf("%d failure(s)\n", failures);
	return failures ? 1 : 0;
}
