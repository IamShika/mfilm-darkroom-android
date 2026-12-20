#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <math.h>
#include <stdint.h>
#define FOS_PRINT_W 720
#define FOS_PRINT_H 480
#define BGW FOS_PRINT_W
#define BGH FOS_PRINT_H
enum { FOS_BLOOM_OFF, FOS_BLOOM_BLOOM, FOS_BLOOM_DIFFUSION, FOS_BLOOM_HALATION, FOS_BLOOM_MOTION, FOS_BLOOM_STREAK };
static void *fos_port_alloc(int n){return malloc(n);} static void fos_port_free(void*p){free(p);}
struct fos_dev { uint8_t *rgb; float *bloom; int image,px0,pw,py0,ph,rows_axis_x,ox0,ow;
 int bloom_style,bloom_amount,bloom_range,bloom_spread,bloom_warmth,bloom_direction,bloom_softness; };
#include "glow_block.c"
int main(int argc,char**argv){ /* in.rgb out.rgb style amount range spread warmth dir soft */
 struct fos_dev d={0}; d.rgb=malloc(720*480*3); FILE*f=fopen(argv[1],"rb"); fread(d.rgb,1,720*480*3,f); fclose(f);
 d.bloom_style=atoi(argv[3]); d.bloom_amount=atoi(argv[4]); d.bloom_range=atoi(argv[5]); d.bloom_spread=atoi(argv[6]);
 d.bloom_warmth=atoi(argv[7]); d.bloom_direction=atoi(argv[8]); d.bloom_softness=atoi(argv[9]);
 bloom_build(&d); bloom_apply_rows(&d,0,480);
 f=fopen(argv[2],"wb"); fwrite(d.rgb,1,720*480*3,f); fclose(f); return 0; }
