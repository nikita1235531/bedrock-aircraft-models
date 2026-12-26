"""Synthetic legacy entity and inventory. No live save is used."""
import sys
import zlib
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
from migrate_world import migrate, nbt


class MigrationTest(unittest.TestCase):
    def test_world_copy(self):
        with TemporaryDirectory() as tmp:
            source = Path(tmp) / "old"
            target = Path(tmp) / "new"
            (source / "entities").mkdir(parents=True)
            stack = nbt.Compound(id=nbt.String("cruisemissiles:missile_kh59m"), count=nbt.Int(2))
            unknown = nbt.Compound(id=nbt.String("cruisemissiles:unknown"))
            root = nbt.File({"Data": nbt.Compound(Inventory=nbt.List([stack, unknown]))})
            root.save(source / "level.dat", gzipped=True)
            drone = nbt.Compound(id=nbt.String("cruisemissiles:kvn"), FlightBlocksFiber=nbt.Long(345))
            raw = BytesIO()
            nbt.File({"Entities": nbt.List([drone])}).write(raw)
            data = b"\x02" + zlib.compress(raw.getvalue())
            region = source / "entities/r.0.0.mca"
            original = (513).to_bytes(4, "big").ljust(8192, b"\0")
            original += (len(data).to_bytes(4, "big") + data).ljust(4096, b"\0")
            region.write_bytes(original)
            report = migrate(source, target)
            self.assertEqual(report["unmapped cruisemissiles:unknown"], 1)
            self.assertEqual(region.read_bytes(), original)
            inv = nbt.load(target / "level.dat")["Data"]["Inventory"]
            self.assertEqual(inv[0]["id"], "flightblocks:kh59m")
            self.assertEqual(inv[0]["count"], 2)
            self.assertEqual(inv[1], unknown)
            data = (target / "entities/r.0.0.mca").read_bytes()
            offset = int.from_bytes(data[:3], "big") * 4096
            edited = nbt.File.parse(BytesIO(zlib.decompress(data[offset+5:])))["Entities"][0]
            self.assertEqual(edited["id"], "flightblocks:kvn")
            self.assertEqual(edited["FlightBlocksFiber"], 345)
            with self.assertRaises(ValueError):
                migrate(source, target)
            with self.assertRaises(ValueError):
                migrate(source, source / "new")


if __name__ == "__main__":
    unittest.main()
