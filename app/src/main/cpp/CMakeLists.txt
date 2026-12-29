cmake_minimum_required(VERSION 3.18)
set(PLAY_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../../../engine/ps2_core/play)
if(NOT EXISTS ${PLAY_DIR}/Source/CMakeLists.txt)
	message(FATAL_ERROR "PS2 core missing. Run scripts/fetch_core.sh first.")
endif()
set(CMAKE_MODULE_PATH ${PLAY_DIR}/deps/Dependencies/cmake-modules ${CMAKE_MODULE_PATH})
include(Header)
project(we49)

set(ENABLE_AMAZON_S3 OFF CACHE BOOL "" FORCE)
add_subdirectory(${PLAY_DIR}/Source ${CMAKE_CURRENT_BINARY_DIR}/PlayCore)
add_subdirectory(${PLAY_DIR}/Source/gs/GSH_OpenGL ${CMAKE_CURRENT_BINARY_DIR}/gs/GSH_OpenGL)
add_subdirectory(${PLAY_DIR}/Source/gs/GSH_Vulkan ${CMAKE_CURRENT_BINARY_DIR}/gs/GSH_Vulkan)

set(GLUE ${PLAY_DIR}/Source/ui_android) # upstream surface + audio backends
add_library(we49 SHARED
	NativeBridge.cpp
	Core/EmulationCore.cpp
	Core/AppBasePath.cpp
	Compatibility/IsoInspector.cpp
	${GLUE}/GSH_OpenGLAndroid.cpp
	${GLUE}/GSH_VulkanAndroid.cpp
	${GLUE}/SH_OpenSL.cpp
)
target_include_directories(we49 PRIVATE ${CMAKE_CURRENT_SOURCE_DIR} ${GLUE})
target_link_libraries(we49 gsh_vulkan gsh_opengl PlayCore android log OpenSLES)
