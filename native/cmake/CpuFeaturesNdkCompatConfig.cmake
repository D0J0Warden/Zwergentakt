# Tesseract sucht dieses Paket auf Android immer, benutzt es ohne HAVE_ANDROID_GETCPUFAMILY aber nicht.
if(NOT TARGET CpuFeatures::ndk_compat)
    add_library(CpuFeatures::ndk_compat INTERFACE IMPORTED)
endif()
