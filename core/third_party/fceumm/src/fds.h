#ifndef _FCEU_FDS_H
#define _FCEU_FDS_H

#include "file.h"

uint8_t *FDSROM_ptr(void);
uint32_t FDSROM_size(void);

void FCEU_FDSInsert(int oride);
void FCEU_FDSEject(void);
void FCEU_FDSSelect(void);
void fceumm_storm_fds_eject(void);
int  fceumm_storm_fds_toggle_insert(void);
void fceumm_storm_fds_get_status(int* out_disk, int* out_side, int* out_num_disks, int* out_inserted);
int  fceumm_storm_fds_set_disk_side(int disk, int side);

int FDSLoad(const char *name, FCEUFILE *fp);

#endif
