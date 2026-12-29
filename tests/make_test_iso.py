#!/usr/bin/env python3
"""Builds synthetic PS2-style discs (no game data). Needs: pip install pycdlib"""
import io, struct, sys, pycdlib

def elf():
    base = 0x00100000
    code = [
        0x3C080020,  # lui   t0, 0x0020
        0x3C095745,  # lui   t1, 0x5745
        0x35293439,  # ori   t1, t1, 0x3439
        0xAD090000,  # sw    t1, 0(t0)
        0x254A0001,  # loop: addiu t2, t2, 1
        0xAD0A0004,  # sw    t2, 4(t0)
        0x1000FFFD,  # beq   zero, zero, loop
        0x00000000,  # nop
    ]
    body = struct.pack('<%dI' % len(code), *code)
    ident = b'\x7fELF\x01\x01\x01' + bytes(9)
    header = ident + struct.pack('<HHIIIIIHHHHHH', 2, 8, 1, base, 52, 0, 0x20924001, 52, 32, 1, 40, 0, 0)
    program = struct.pack('<IIIIIIII', 1, 0x100, base, base, len(body), len(body), 5, 0x10)
    return (header + program).ljust(0x100, b'\0') + body

def build(path, files):
    iso = pycdlib.PyCdlib()
    iso.new(interchange_level=4, vol_ident='WE49TEST')
    for name, data in files:
        iso.add_fp(io.BytesIO(data), len(data), '/%s;1' % name)
    iso.write(path)
    iso.close()

out = sys.argv[1]
cnf = b'BOOT2 = cdrom0:\\TEST_000.01;1\r\nVER = 1.00\r\nVMODE = NTSC\r\n'
build(out + '/good.iso', [('SYSTEM.CNF', cnf), ('TEST_000.01', elf())])
build(out + '/no_cnf.iso', [('README.TXT', b'x')])
build(out + '/no_elf.iso', [('SYSTEM.CNF', cnf)])
build(out + '/bad_elf.iso', [('SYSTEM.CNF', cnf), ('TEST_000.01', b'Z' * 256)])
good = open(out + '/good.iso', 'rb').read()
open(out + '/truncated.iso', 'wb').write(good[:-4096])
open(out + '/garbage.iso', 'wb').write(b'\x55' * 65536)
open(out + '/empty.iso', 'wb').close()

# Sparse >4 GiB image: relocate the boot ELF past the 32-bit offset limit.
data = bytearray(good)
rec = data.index(b'TEST_000.01;1', 17 * 2048) - 33
lba = 2200000
data[rec + 2:rec + 10] = struct.pack('<I', lba) + struct.pack('>I', lba)
with open(out + '/big.iso', 'wb') as f:
    f.write(data)
    f.seek(lba * 2048)
    f.write(elf())
