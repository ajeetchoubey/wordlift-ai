#include "tinyasr.h"
#include "llama.h"
#include <memory>
#include <vector>
#include <string>
#include <algorithm>
#include <stdexcept>
#include <cmath>
using namespace std;
static string transcribe(string dir, string lang, const short *pcm, int count) {
    char err[512]={};
    unique_ptr<tinyasr_models,decltype(&tinyasr_free)> m(tinyasr_load_file((dir+"/"+lang).c_str(),(dir+"/vad").c_str(),err,sizeof err),tinyasr_free);
    if (!m) throw runtime_error("Voice model unavailable");
    unique_ptr<tinyasr_file,decltype(&tinyasr_file_free)> f(tinyasr_file_new(m.get(),lang.c_str(),4,err,sizeof err),tinyasr_file_free);
    if (!f) throw runtime_error("Language unavailable");
    string out="[";
    auto drain=[&](){
        while (auto chunk=tinyasr_file_next(f.get())) {
            if(out.size()>1)out+=",";
            out+=chunk;
        }
    };
    for(int i=0;i<count;i+=8000){
        float audio[8000]; int n=min(8000,count-i);
        for (int j=0;j<n;j++)audio[j]=pcm[i+j]/32768.f;
        tinyasr_file_push(f.get(),audio,n); drain();
    }
    tinyasr_file_finish(f.get());drain();
    return out+"]";
}
static string generate(string path, string prompt){
    static bool ready=[](){llama_backend_init();return true;}();
    (void)ready;
    auto mp=llama_model_default_params(); mp.n_gpu_layers=0;
    unique_ptr<llama_model,decltype(&llama_model_free)> model(llama_model_load_from_file(path.c_str(),mp),llama_model_free);
    if(!model)throw runtime_error("Unable to load writer. Try the smaller model.");
    auto v=llama_model_get_vocab(model.get());
    vector<llama_token> input(1536);
    int n=llama_tokenize(v,prompt.data(),prompt.size(),input.data(),input.size(),false,true);
    if(n<=0)throw runtime_error("Try a shorter message.");
    auto cp=llama_context_default_params();
    cp.n_ctx=2048;cp.n_batch=512;cp.n_ubatch=64;cp.n_threads=4;cp.n_threads_batch=4;
    unique_ptr<llama_context,decltype(&llama_free)> ctx(llama_init_from_model(model.get(),cp),llama_free);
    if(!ctx)throw runtime_error("Low memory. Try the smaller model.");
    for(int i=0;i<n;i+=512)
        if(llama_decode(ctx.get(),llama_batch_get_one(input.data()+i,min(512,n-i))))throw runtime_error("Could not process this text.");
    unique_ptr<llama_sampler,decltype(&llama_sampler_free)> s(llama_sampler_init_greedy(),llama_sampler_free);
    string out;
    for(int i=0;i<480;i++){
        auto id=llama_sampler_sample(s.get(),ctx.get(),-1);
        if(llama_vocab_is_eog(v,id))return out;
        char buf[1024];
        int k=llama_token_to_piece(v,id,buf,sizeof buf,0,false);
        if(k<0)throw runtime_error("Could not read output.");
        out.append(buf,k);
        if(llama_decode(ctx.get(),llama_batch_get_one(&id,1)))throw runtime_error("Could not finish rewriting.");
    }
    throw runtime_error("Output too long. Try a shorter message.");
}
#ifdef __ANDROID__
#include <jni.h>
static string pathstr(JNIEnv *e,jstring p){
    auto c=e->GetStringUTFChars(p,nullptr);string s(c);e->ReleaseStringUTFChars(p,c);return s;
}
template<class F> static jbyteArray runNative(JNIEnv *e,F task){
    try{
        string out=task();
        auto bytes=e->NewByteArray(out.size());
        if(bytes)e->SetByteArrayRegion(bytes,0,out.size(),(const jbyte*)out.data());
        return bytes;
    }catch(const exception &x){e->ThrowNew(e->FindClass("java/lang/IllegalStateException"),x.what()); return nullptr;}
}
extern "C" JNIEXPORT jbyteArray JNICALL Java_in_wordlift_offline_Native_write(JNIEnv *e,jobject,jstring path,jbyteArray b){
    return runNative(e,[&](){
        string prompt(e->GetArrayLength(b),'\0');
        e->GetByteArrayRegion(b,0,prompt.size(),(jbyte*)prompt.data());
        return generate(pathstr(e,path),prompt);
    });
}
extern "C" JNIEXPORT jbyteArray JNICALL Java_in_wordlift_offline_Native_hear(JNIEnv *e,jobject,jstring dir,jstring lang,jshortArray a){
    return runNative(e,[&](){
        vector<short> pcm(e->GetArrayLength(a));
        e->GetShortArrayRegion(a,0,pcm.size(),pcm.data());
        return transcribe(pathstr(e,dir),pathstr(e,lang),pcm.data(),pcm.size());
    });
}
#else
#include <iostream>
#include <fstream>
int main(int argc,char**argv){
    if(argc==2){string prompt((istreambuf_iterator<char>(cin)),{});cout<<generate(argv[1],prompt)<<endl;}
    else {ifstream f(argv[3],ios::binary);vector<short> buf(960000);f.read((char*)buf.data(),buf.size()*2);cout<<transcribe(argv[1],argv[2],buf.data(),f.gcount()/2)<<endl;}
}
#endif
