#include <windows.h>

#include <propkey.h>
#include <propsys.h>
#include <shlobj.h>
#include <shobjidl.h>
#include <wrl/client.h>

#include <cstdint>

using Microsoft::WRL::ComPtr;

namespace {

// Copies |bitmap| into |out| as top-down BGRA. False if it does not fit.
bool CopyPixels(HBITMAP bitmap, uint8_t* out, int capacity, int* width,
                int* height) {
  BITMAP info = {};
  if (!::GetObject(bitmap, sizeof(info), &info)) return false;
  const int w = info.bmWidth;
  const int h = info.bmHeight < 0 ? -info.bmHeight : info.bmHeight;
  if (w <= 0 || h <= 0 || static_cast<int64_t>(w) * h * 4 > capacity) {
    return false;
  }

  BITMAPINFO format = {};
  format.bmiHeader.biSize = sizeof(format.bmiHeader);
  format.bmiHeader.biWidth = w;
  format.bmiHeader.biHeight = -h;  // top-down
  format.bmiHeader.biPlanes = 1;
  format.bmiHeader.biBitCount = 32;
  format.bmiHeader.biCompression = BI_RGB;
  HDC dc = ::GetDC(nullptr);
  const int lines =
      ::GetDIBits(dc, bitmap, 0, h, out, &format, DIB_RGB_COLORS);
  ::ReleaseDC(nullptr, dc);
  if (lines != h) return false;

  // Video frames are opaque, but the alpha byte is often left at zero.
  for (int i = 3; i < w * h * 4; i += 4) out[i] = 255;
  *width = w;
  *height = h;
  return true;
}

void ReadDetails(const wchar_t* path, int64_t* duration_ms, int* video_width,
                 int* video_height) {
  ComPtr<IPropertyStore> store;
  if (FAILED(::SHGetPropertyStoreFromParsingName(path, nullptr, GPS_DEFAULT,
                                                 IID_PPV_ARGS(&store)))) {
    return;
  }
  PROPVARIANT value;
  ::PropVariantInit(&value);
  if (SUCCEEDED(store->GetValue(PKEY_Media_Duration, &value)) &&
      value.vt == VT_UI8) {
    *duration_ms = static_cast<int64_t>(value.uhVal.QuadPart / 10000);
  }
  ::PropVariantClear(&value);
  if (SUCCEEDED(store->GetValue(PKEY_Video_FrameWidth, &value)) &&
      value.vt == VT_UI4) {
    *video_width = static_cast<int>(value.ulVal);
  }
  ::PropVariantClear(&value);
  if (SUCCEEDED(store->GetValue(PKEY_Video_FrameHeight, &value)) &&
      value.vt == VT_UI4) {
    *video_height = static_cast<int>(value.ulVal);
  }
  ::PropVariantClear(&value);
}

}  // namespace

// Gets the thumbnail File Explorer shows for |path| (from Windows' own cache
// when it is there) and the video's length and size. Called from Dart through
// FFI on a background isolate. Returns 1 when |out| holds a picture; the details
// are filled in either way when Windows knows them.
extern "C" __declspec(dllexport) int ZevixVideoThumbnail(
    const wchar_t* path, int size, uint8_t* out, int capacity, int* width,
    int* height, int64_t* duration_ms, int* video_width, int* video_height) {
  *width = *height = *video_width = *video_height = 0;
  *duration_ms = 0;
  const HRESULT init = ::CoInitializeEx(nullptr, COINIT_MULTITHREADED);
  bool has_picture = false;
  {
    ComPtr<IShellItemImageFactory> factory;
    if (SUCCEEDED(::SHCreateItemFromParsingName(path, nullptr,
                                                IID_PPV_ARGS(&factory)))) {
      HBITMAP bitmap = nullptr;
      if (SUCCEEDED(factory->GetImage({size, size}, SIIGBF_THUMBNAILONLY,
                                      &bitmap)) &&
          bitmap) {
        has_picture = CopyPixels(bitmap, out, capacity, width, height);
        ::DeleteObject(bitmap);
      }
    }
    ReadDetails(path, duration_ms, video_width, video_height);
  }
  if (SUCCEEDED(init)) ::CoUninitialize();
  return has_picture ? 1 : 0;
}
