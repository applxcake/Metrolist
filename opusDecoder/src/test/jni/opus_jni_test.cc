#ifdef NDEBUG
#undef NDEBUG
#endif

#include "../../main/jni/opus_jni.cc"

#include <cassert>
#include <cstdarg>

namespace {
int initCalls;
int directBufferCalls;
bool initThrows;
jint expectedOutputSize;
alignas(float) uint8_t output[5760 * 2 * sizeof(float)];

jobject InitOutput(JNIEnv*, jobject, jmethodID, va_list args) {
  ++initCalls;
  assert(va_arg(args, jlong) == 123);
  assert(va_arg(args, jint) == expectedOutputSize);
  return reinterpret_cast<jobject>(output);
}

jboolean ExceptionCheck(JNIEnv*) { return initThrows ? JNI_TRUE : JNI_FALSE; }

void* DirectBufferAddress(JNIEnv*, jobject buffer) {
  ++directBufferCalls;
  return reinterpret_cast<void*>(buffer);
}

void DecodeInitializesOutputOnce(JNIEnv* env, bool outputFloat) {
  int error;
  const unsigned char mapping[] = {0, 1};
  OpusDecoderContext context;
  context.decoder =
      opus_multistream_decoder_create(48000, 2, 1, 1, mapping, &error);
  assert(error == OPUS_OK);
  context.channelCount = 2;
  context.outputFloat = outputFloat;
  const jlong nativeContext = reinterpret_cast<intptr_t>(&context);
  expectedOutputSize = sizeof(output) / (outputFloat ? 1 : 2);
  const int bytesPerFrame = 2 * (outputFloat ? sizeof(float) : sizeof(int16_t));
  uint8_t silence[] = {0xf8, 0xff, 0xfe};

  initCalls = directBufferCalls = 0;
  initThrows = false;
  assert(opusDecode(env, nullptr, nativeContext, 123,
                    reinterpret_cast<jobject>(silence), sizeof(silence),
                    nullptr) == 960 * bytesPerFrame);
  assert(initCalls == 1);
  assert(directBufferCalls == 2);
  assert(context.errorCode == OPUS_OK);

  uint8_t invalidPacket[] = {0xff};
  initCalls = 0;
  assert(opusDecode(env, nullptr, nativeContext, 123,
                    reinterpret_cast<jobject>(invalidPacket),
                    sizeof(invalidPacket), nullptr) == OPUS_INVALID_PACKET);
  assert(initCalls == 1);
  assert(context.errorCode == OPUS_INVALID_PACKET);

  initCalls = directBufferCalls = 0;
  initThrows = true;
  assert(opusDecode(env, nullptr, nativeContext, 123,
                    reinterpret_cast<jobject>(silence), sizeof(silence),
                    nullptr) == -1);
  assert(initCalls == 1);
  assert(directBufferCalls == 1);
  opus_multistream_decoder_destroy(context.decoder);
}
}  // namespace

int main() {
  JNINativeInterface_ functions = {};
  functions.CallObjectMethodV = InitOutput;
  functions.ExceptionCheck = ExceptionCheck;
  functions.GetDirectBufferAddress = DirectBufferAddress;
  JNIEnv env = {&functions};
  DecodeInitializesOutputOnce(&env, false);
  DecodeInitializesOutputOnce(&env, true);
}
