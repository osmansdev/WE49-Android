// JNI boundary. All calls arrive on the Android main thread; input values are atomics
// read by the emulation thread. Rendering and audio run on threads owned by Play!.
#include <jni.h>
#include <unistd.h>
#include <stdexcept>
#include <string>
#include <android/asset_manager_jni.h>
#include <android/native_window_jni.h>
#include "AppConfig.h"
#include "PathUtils.h"
#include "android/AssetManager.h"
#include "android/ContentResolver.h"
#include "android/JavaVM.h"
#include "android/android_database_Cursor.h"
#include "android/android_net_Uri.h"
#include "android/android_os_ParcelFileDescriptor.h"
#include "gs/GSHandler.h"
#include "GSH_OpenGLAndroid.h"
#include "GSH_VulkanAndroid.h"
#include "SH_OpenSL.h"
#include "Compatibility/IsoInspector.h"
#include "Core/EmulationCore.h"

namespace
{
	we49::EmulationCore g_core;
	ANativeWindow* g_window = nullptr;

	std::string toString(JNIEnv* env, jstring value)
	{
		const char* chars = env->GetStringUTFChars(value, nullptr);
		std::string result(chars);
		env->ReleaseStringUTFChars(value, chars);
		return result;
	}

	template <typename F>
	void guard(JNIEnv* env, F&& body)
	{
		try
		{
			body();
		}
		catch(const std::exception& e)
		{
			env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
		}
	}

	std::string jsonEscape(const std::string& value)
	{
		std::string out;
		for(unsigned char c : value)
		{
			if(c == '"' || c == '\\') out += '\\';
			out += (c < 0x20 || c > 0x7E) ? '?' : static_cast<char>(c);
		}
		return out;
	}
}

#define JNI(type, name) extern "C" JNIEXPORT type JNICALL Java_com_we49_android_NativeBridge_##name

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*)
{
	Framework::CJavaVM::SetJavaVM(vm);
	android::content::ContentResolver_ClassInfo::GetInstance().PrepareClassInfo();
	android::database::Cursor_ClassInfo::GetInstance().PrepareClassInfo();
	android::net::Uri_ClassInfo::GetInstance().PrepareClassInfo();
	android::os::ParcelFileDescriptor_ClassInfo::GetInstance().PrepareClassInfo();
	return JNI_VERSION_1_6;
}

JNI(void, initialize)(JNIEnv* env, jobject, jstring filesDir, jstring cacheDir, jobject assets, jobject resolver)
{
	static jobject assetsRef = nullptr;
	if(assetsRef) return;
	assetsRef = env->NewGlobalRef(assets); // keeps the native AAssetManager alive
	Framework::PathUtils::SetFilesDirPath(toString(env, filesDir).c_str());
	Framework::PathUtils::SetCacheDirPath(toString(env, cacheDir).c_str());
	Framework::Android::CAssetManager::GetInstance().SetAssetManager(AAssetManager_fromJava(env, assetsRef));
	Framework::Android::CContentResolver::GetInstance().SetContentResolver(
	    Framework::CJavaObject::CastTo<android::content::ContentResolver>(resolver));
	guard(env, [] {
		g_core.initialize();
		CGSH_OpenGL::RegisterPreferences();
	});
}

// Returns a JSON object; reads only the sectors it needs.
JNI(jstring, inspectIso)(JNIEnv* env, jobject, jint fd)
{
	auto info = we49::inspectIso(fd);
	std::string json = std::string("{\"valid\":") + (info.valid ? "true" : "false") +
	                   ",\"error\":\"" + jsonEscape(info.error) + "\",\"size\":" + std::to_string(info.fileSize) +
	                   ",\"volume\":\"" + jsonEscape(info.volumeId) + "\",\"boot\":\"" + jsonEscape(info.bootPath) +
	                   "\",\"serial\":\"" + jsonEscape(info.serial) + "\",\"video\":\"" + jsonEscape(info.videoMode) +
	                   "\",\"elfSize\":" + std::to_string(info.elfSize) + ",\"files\":" + std::to_string(info.rootEntries.size()) + "}";
	return env->NewStringUTF(json.c_str());
}

JNI(void, configureGraphics)(JNIEnv* env, jobject, jint resolution, jboolean bilinear, jint aspect, jboolean widescreen, jboolean limitFrameRate)
{
	guard(env, [&] {
		auto& config = CAppConfig::GetInstance();
		config.SetPreferenceBoolean(PREF_CGSH_OPENGL_FORCEBILINEARTEXTURES, bilinear);
		config.SetPreferenceInteger(PREF_CGSHANDLER_PRESENTATION_MODE, aspect);
		config.SetPreferenceBoolean(PREF_CGSHANDLER_WIDESCREEN, widescreen);
		config.SetPreferenceBoolean("ps2.limitframerate", limitFrameRate);
		g_core.setResolution(resolution);
	});
}

// First call creates the renderer; later calls (surface recreated) re-attach the window.
JNI(void, attachSurface)(JNIEnv* env, jobject, jobject surface, jboolean vulkan)
{
	guard(env, [&] {
		ANativeWindow* window = ANativeWindow_fromSurface(env, surface);
		if(!window) throw std::runtime_error("No native window.");
		auto handler = g_core.vm()->GetGSHandler();
		if(!handler)
		{
			g_core.setRenderer(vulkan ? CGSH_VulkanAndroid::GetFactoryFunction(window)
			                          : CGSH_OpenGLAndroid::GetFactoryFunction(window));
		}
		else if(auto listener = dynamic_cast<INativeWindowUpdateListener*>(handler))
		{
			listener->SetWindow(window);
		}
		if(g_window) ANativeWindow_release(g_window);
		g_window = window;
	});
}

JNI(void, loadGame)(JNIEnv* env, jobject, jstring path, jboolean audio)
{
	guard(env, [&] {
		g_core.setAudio(audio ? CSoundHandler::FactoryFunction(&CSH_OpenSL::HandlerFactory) : CSoundHandler::FactoryFunction());
		g_core.loadGame(toString(env, path));
		g_core.start();
	});
}

JNI(void, resume)(JNIEnv* env, jobject) { guard(env, [] { g_core.resume(); }); }
JNI(void, pause)(JNIEnv* env, jobject) { guard(env, [] { g_core.pause(); }); }
JNI(void, reset)(JNIEnv* env, jobject) { guard(env, [] { g_core.reset(); }); }

JNI(void, shutdownSession)(JNIEnv* env, jobject)
{
	guard(env, [] {
		g_core.releaseRenderer();
		if(g_window) ANativeWindow_release(g_window);
		g_window = nullptr;
	});
}

JNI(void, setInput)(JNIEnv*, jobject, jint button, jfloat value) { g_core.setControllerInput(button, value); }

JNI(jboolean, saveState)(JNIEnv* env, jobject, jint slot)
{
	bool ok = false;
	guard(env, [&] { ok = g_core.saveState(slot); });
	return ok;
}

JNI(jboolean, loadState)(JNIEnv* env, jobject, jint slot)
{
	bool ok = false;
	guard(env, [&] { ok = g_core.loadState(slot); });
	return ok;
}

JNI(jintArray, takeStats)(JNIEnv* env, jobject)
{
	auto stats = g_core.getPerformanceStats();
	jint values[2] = {static_cast<jint>(stats.frames), static_cast<jint>(stats.drawCalls)};
	jintArray result = env->NewIntArray(2);
	env->SetIntArrayRegion(result, 0, 2, values);
	return result;
}
