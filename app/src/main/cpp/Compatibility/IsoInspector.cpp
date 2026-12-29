#include "IsoInspector.h"
#include <algorithm>
#include <cctype>
#include <cstring>
#include <sys/stat.h>
#include <unistd.h>

namespace we49
{
namespace
{
	constexpr uint32_t SECTOR = 2048;
	constexpr uint32_t MAX_DIR = 4 * 1024 * 1024;

	struct Entry
	{
		std::string name;
		uint32_t lba = 0;
		uint32_t size = 0;
		bool dir = false;
	};

	uint32_t le32(const uint8_t* p)
	{
		return uint32_t(p[0]) | (uint32_t(p[1]) << 8) | (uint32_t(p[2]) << 16) | (uint32_t(p[3]) << 24);
	}

	bool readAt(int fd, uint64_t offset, void* dst, size_t size)
	{
		auto out = static_cast<uint8_t*>(dst);
		while(size)
		{
			ssize_t n = pread(fd, out, size, static_cast<off_t>(offset));
			if(n <= 0) return false;
			out += n;
			offset += n;
			size -= n;
		}
		return true;
	}

	std::string upper(std::string s)
	{
		for(auto& c : s) c = static_cast<char>(toupper(static_cast<unsigned char>(c)));
		return s;
	}

	std::string stripVersion(const std::string& s) { return s.substr(0, s.find(';')); }

	bool listDir(int fd, const Entry& dir, std::vector<Entry>& out)
	{
		if(dir.size > MAX_DIR) return false;
		std::vector<uint8_t> data(dir.size);
		if(!readAt(fd, uint64_t(dir.lba) * SECTOR, data.data(), data.size())) return false;
		size_t pos = 0;
		while(pos < data.size())
		{
			uint8_t length = data[pos];
			if(length == 0)
			{
				pos = (pos / SECTOR + 1) * SECTOR; // records never cross sectors
				continue;
			}
			if(length < 34 || pos + length > data.size()) return false;
			const uint8_t* r = data.data() + pos;
			uint8_t nameLength = r[32];
			if(33 + nameLength > length) return false;
			if(!(nameLength == 1 && r[33] <= 1)) // skip "." and ".."
			{
				Entry e;
				e.name.assign(reinterpret_cast<const char*>(r + 33), nameLength);
				e.lba = le32(r + 2);
				e.size = le32(r + 10);
				e.dir = (r[25] & 2) != 0;
				out.push_back(e);
			}
			pos += length;
		}
		return true;
	}

	bool find(const std::vector<Entry>& entries, const std::string& name, Entry& out)
	{
		for(const auto& e : entries)
		{
			if(upper(stripVersion(e.name)) == upper(stripVersion(name)))
			{
				out = e;
				return true;
			}
		}
		return false;
	}

	std::string serialFromName(const std::string& name)
	{
		// AAAA_NNN.NN
		if(name.size() != 11 || name[4] != '_' || name[8] != '.') return "";
		for(int i : {0, 1, 2, 3}) if(!isalpha(static_cast<unsigned char>(name[i]))) return "";
		for(int i : {5, 6, 7, 9, 10}) if(!isdigit(static_cast<unsigned char>(name[i]))) return "";
		return upper(name.substr(0, 4)) + "-" + name.substr(5, 3) + name.substr(9, 2);
	}
}

IsoInfo inspectIso(int fd)
{
	IsoInfo info;
	auto fail = [&info](const char* message) {
		info.error = message;
		return info;
	};

	struct stat st;
	if(fd < 0 || fstat(fd, &st) != 0) return fail("Cannot access the file.");
	info.fileSize = static_cast<uint64_t>(st.st_size);

	uint8_t pvd[SECTOR];
	if(!readAt(fd, 16 * SECTOR, pvd, sizeof(pvd))) return fail("File is too small to be a disc image.");
	if(pvd[0] != 1 || memcmp(pvd + 1, "CD001", 5) != 0)
		return fail("Not a 2048-byte/sector ISO9660 image (raw BIN, compressed or wrong format).");

	info.volumeId.assign(reinterpret_cast<const char*>(pvd + 40), 32);
	info.volumeId.erase(info.volumeId.find_last_not_of(' ') + 1);

	if(uint64_t(le32(pvd + 80)) * SECTOR > info.fileSize)
		return fail("Image is truncated: smaller than the size recorded on the disc.");

	Entry root;
	root.lba = le32(pvd + 156 + 2);
	root.size = le32(pvd + 156 + 10);
	std::vector<Entry> entries;
	if(!listDir(fd, root, entries)) return fail("Root directory is corrupted.");
	for(const auto& e : entries) info.rootEntries.push_back(stripVersion(e.name) + (e.dir ? "/" : ""));

	Entry cnf;
	if(!find(entries, "SYSTEM.CNF", cnf)) return fail("SYSTEM.CNF not found: not a PlayStation 2 disc.");
	if(cnf.size == 0 || cnf.size > 4096) return fail("SYSTEM.CNF has an invalid size.");
	std::string text(cnf.size, '\0');
	if(!readAt(fd, uint64_t(cnf.lba) * SECTOR, &text[0], text.size())) return fail("Cannot read SYSTEM.CNF.");

	size_t start = 0;
	while(start < text.size())
	{
		size_t end = text.find('\n', start);
		if(end == std::string::npos) end = text.size();
		std::string line = text.substr(start, end - start);
		line.erase(std::remove_if(line.begin(), line.end(), [](unsigned char c) { return isspace(c) != 0; }), line.end());
		auto eq = line.find('=');
		if(eq != std::string::npos)
		{
			auto key = upper(line.substr(0, eq));
			if(key == "BOOT2") info.bootPath = line.substr(eq + 1);
			if(key == "VMODE") info.videoMode = line.substr(eq + 1);
		}
		start = end + 1;
	}
	if(info.bootPath.empty()) return fail("No BOOT2 entry: not a PlayStation 2 game disc.");

	// cdrom0:\DIR\FILE;1
	std::string path = info.bootPath.substr(info.bootPath.find(':') + 1);
	std::replace(path.begin(), path.end(), '\\', '/');
	std::vector<Entry> current = entries;
	Entry elf;
	size_t pos = 0;
	int depth = 0;
	while(true)
	{
		while(pos < path.size() && path[pos] == '/') pos++;
		size_t next = path.find('/', pos);
		std::string part = path.substr(pos, next == std::string::npos ? std::string::npos : next - pos);
		if(!find(current, part, elf)) return fail("Boot executable named in SYSTEM.CNF is missing.");
		if(next == std::string::npos) break;
		if(!elf.dir || ++depth > 8) return fail("Invalid boot path.");
		std::vector<Entry> child;
		if(!listDir(fd, elf, child)) return fail("A directory is corrupted.");
		current.swap(child);
		pos = next + 1;
	}

	uint8_t header[20];
	if(elf.size < 52 || uint64_t(elf.lba) * SECTOR + elf.size > info.fileSize ||
	   !readAt(fd, uint64_t(elf.lba) * SECTOR, header, sizeof(header)))
		return fail("Boot executable is truncated.");
	if(memcmp(header, "\x7f" "ELF", 4) != 0 || header[4] != 1 || header[18] != 8)
		return fail("Boot file is not a 32-bit MIPS ELF.");

	info.elfSize = elf.size;
	info.serial = serialFromName(stripVersion(elf.name));
	info.valid = true;
	return info;
}
}
