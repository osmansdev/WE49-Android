// Play! requires each application to define where its data lives.
// Android: <filesDir>/play (app-private: memory cards, save states, settings).
#include "AppConfig.h"
#include "PathUtils.h"

fs::path CAppConfig::GetBasePath() const
{
	auto path = Framework::PathUtils::GetPersonalDataPath() / "play";
	Framework::PathUtils::EnsurePathExists(path);
	return path;
}
