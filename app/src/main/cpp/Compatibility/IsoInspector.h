#pragma once
// Read-only PS2 disc inspection using pread(): never loads the image into RAM, never writes.
#include <cstdint>
#include <string>
#include <vector>

namespace we49
{
	struct IsoInfo
	{
		bool valid = false;
		std::string error;
		uint64_t fileSize = 0;
		std::string volumeId;
		std::string bootPath; // BOOT2 value, e.g. cdrom0:\SLPM_663.74;1
		std::string serial;   // e.g. SLPM-66374 (empty if the name is not a serial)
		std::string videoMode;
		uint32_t elfSize = 0;
		std::vector<std::string> rootEntries;
	};

	IsoInfo inspectIso(int fd); // does not close fd
}
