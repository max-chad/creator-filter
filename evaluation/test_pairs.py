"""Small independent checks for the public contrast set and its interchange format."""

import csv
import tempfile
import unittest
from pathlib import Path

import evaluate_pairs as pairs


class ContrastTest(unittest.TestCase):
    def setUp(self):
        self.rows = pairs.load()

    def test_sizes_and_ceiling(self):
        self.assertEqual(len(self.rows), 384)
        self.assertEqual(sum(r["linked"] == "0" for r in self.rows), 288)
        gold = {r["id"]: r["positive"] for r in self.rows}
        self.assertEqual(pairs.counts(self.rows, gold), (192, 0, 0, 192, 192))
        self.assertEqual(pairs.counts(self.rows, dict.fromkeys(gold, False)), (0, 0, 192, 192, 0))
        self.assertEqual(pairs.counts(self.rows, dict.fromkeys(gold, True)), (192, 192, 0, 0, 0))

    def test_damaged_fixtures(self):
        with tempfile.TemporaryDirectory() as tmp:
            d = Path(tmp)
            for name in ("inputs.tsv", "labels.tsv"):
                (d / name).write_bytes((pairs.DATA / name).read_bytes())
            key = d / "labels.tsv"
            lines = key.read_text(encoding="utf-8").splitlines()
            first = lines[1].split("\t")
            other = next(x for x in lines[2:] if x.split("\t")[1] == first[1])
            for index, bad in [(0, "missing"), (4, other.split("\t")[-1]), (3, "9"), (2, "wrong")]:
                changed = first.copy()
                changed[index] = bad
                key.write_text("\n".join([lines[0], "\t".join(changed)] + lines[2:]), encoding="utf-8")
                with self.assertRaises(ValueError):
                    pairs.load(d)

    def test_pair_needs_both_sides(self):
        gold = {r["id"]: r["positive"] for r in self.rows}
        pos = next(r for r in self.rows if r["positive"])
        neg = next(r for r in self.rows if r["pair"] == pos["pair"] and not r["positive"])
        gold[pos["id"]], gold[neg["id"]] = False, True
        self.assertEqual(pairs.counts(self.rows, gold), (191, 1, 1, 191, 191))

    def test_file_alignment(self):
        with tempfile.TemporaryDirectory() as tmp:
            f = Path(tmp) / "decisions.tsv"
            records = [r["id"] + ("\tMODEL\n" if r["positive"] else "\tKEEP\n") for r in self.rows]
            for sample in (
                records[:-1],
                records + records[:1],
                ["unknown\t0\n"] + records[1:],
                records[1:] + [self.rows[0]["id"] + "\tmaybe\n"],
            ):
                f.write_text("id\tdecision\n" + "".join(sample), encoding="utf-8")
                with self.assertRaises(ValueError):
                    pairs.read_decisions(f, self.rows)
            f.write_text("id\tdecision\n" + "".join(reversed(records)), encoding="utf-8")
            self.assertEqual(pairs.counts(self.rows, pairs.read_decisions(f, self.rows))[-1], 192)

    def test_blind_sheet(self):
        with tempfile.TemporaryDirectory() as tmp:
            f = Path(tmp) / "blind.tsv"
            for edit in (False, True):
                with f.open("w", encoding="utf-8", newline="") as out:
                    writer = csv.writer(out, delimiter="\t")
                    writer.writerow(["id", "lang", "text", "label"])
                    for row in self.rows:
                        text = "Changed" if edit else row["text"]
                        writer.writerow([row["id"], row["lang"], text, row["label"]])
                if edit:
                    with self.assertRaises(ValueError):
                        pairs.read_decisions(f, self.rows)
                else:
                    self.assertEqual(pairs.counts(self.rows, pairs.read_decisions(f, self.rows))[-1], 192)

    def test_review(self):
        with tempfile.TemporaryDirectory() as tmp:
            f = Path(tmp) / "review.tsv"
            f.write_text(
                "id\tlabel\n" + "".join(r["id"] + "\t" + r["label"] + "\n" for r in self.rows),
                encoding="utf-8",
            )
            decisions = pairs.read_decisions(f, self.rows)
            self.assertEqual(pairs.counts(self.rows, decisions)[-1], 192)
            self.assertEqual(pairs.kappa(192, 0, 0, 192), 1)
            self.assertEqual(pairs.kappa(0, 192, 192, 0), -1)
            self.assertEqual(pairs.kappa(0, 0, 192, 192), 0)
