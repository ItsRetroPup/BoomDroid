package io.github.itsretropup.boomdroid.library

import java.io.File
import java.nio.file.Files
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Test

class LhaTest {

    /**
     * A tiny real LHA archive (level 2 header, -lh5- packed), made with jlha from a 15,860-byte
     * file, with 500 bytes of fake "DOS program" glued in front like Quake's resource.1.
     */
    private val archive: ByteArray = ByteArray(500) + Base64.getDecoder().decode(
            "KwAtbGg1LXIKAAD0PQAAcOImayACtr8ABQAAGCcMAAFzbWFsbC5iaW4AAAZodMMaWJKYKqo4E2IItZgI/pQi3c9RWYOBAVpsU9ai" +
            "eVxmHFW9uP7vvN7TcN8YQerLAHhuxV5KysoVAKMUgsOGSxyGRRzFkBmGhsaQzOljHgKDOmMliDo3fb7/fbv/t9/u7u7u7u77x7u5" +
            "4Rr4bgNrJG220DkQgnzJZ5s4KIMdQQPNmhB0YsGUUWYL0J4J77pCY6nDp52U1DGNkAYxLl1PXhLaxP86jTqYSn8Prk/xcF1NNsr1" +
            "jBY9x/yXBi4wfNEyt4vjK/gui91js0tZtF+RpfSEvXxbkXjy2ZY5Tuk+QpiAvwTnOVSvp/nPCz9LUyVfzuWhTEKTnLp/nuNg1VxB" +
            "nYF65lYZM04S1bRKf32VgQU8+B62XzKWu7VUG/byraKzGJduoeXfD+3bLCgt2lYuTKNm8ZDMiUqX3XfhfOyx70tl1g+JGETG0+RC" +
            "vNsGOobGhTz8RT/3r+0F4SxgkkGe3W4qr5uIepemmaXUZH91izSJlcOkkaPbZZpb1+6LV7v6XOvkoS4O7rNXfkkUafZ5/EdSlwDU" +
            "0hUylP3dRSGRZbhCx4sDN+p2lhM1/IIdqJdG6XbBr8J7Te3Jz1PB9xkzF664b2I+Ftl+73VQidwyWLBcYVdMnvE2e9k2RJ8tOnEI" +
            "rxutBGZVvrZFiWWjzHM8YWTixA/8KqQHAS5rtsYUan+DbREhZ64EE5YaeRKpsF+2fTuHYgda1YQX+ugiCcafruXXiSIlzBevmLjR" +
            "kXESoYDMmVxiYW4zTojtQvJGe5C0OF+6naLdN15AshapJ5W5Tg2xYf7IQFphzv0vzUUxO3sIYNOdWiCi8NW6AA4P0WNsk/bxWFVO" +
            "8gj+4lv7sgQ+W3xPZ3zjmqxizz65mR8lLP8JPe/qZHeFCzF7L+n/0s1SG+rmyZvDWioG2UbHvb3UBb6peXGNyf5tsfJEywsAheHS" +
            "sxk8JHHzYyNZ6kOi6WKN3bS+/n0sDID/b24cA1L789TD1q6wfdi8dCpn+E9GVOPWX2xpEkkvTOi1Hdwsl5J6FL7hf3QmbozMosXf" +
            "1GsQuIyzTMa/f++mzDLXjAer9U1H009Pu3WG9knqPHfT4+YNNRLw7G0GS35rD3/ish5DFQjOrhVMn5TxKn4Z19/Br++gkBilXQm5" +
            "gissZtTIXaVijXPMgPWX9f1pxr/vwx7K2vgRwpvKhlFPLy2Gw7jAQXC69PV6kRKtq0p2nwann1Y+IshdfqReOkThxLNcKbZlGBpR" +
            "MjAD8amm8EZJPdjF90xGHjmDtZfukSb22wW48Mfuygu9hclAis4MdpbEcrT1sGwajzyN9blL85ZfSLbjtE/3uG23P0TZH9rzHqKV" +
            "63r88Yl5b3nidYisQHROmY4MLdPixMEzG52oh2rqNq11S/A9y4ZLD2/fYhTX5b3qJFjBePCS2HzlM/1HkZzkvzw33xPn4M9+LTdd" +
            "jUszpH2lqfmd4Dkn6l99JL88FxhdtqjExUyd151/JIjytUsaDExle9Ncz2xbY0apsoH3+6ebUiw9RJE4XtvaqteiaPsl+L5x6IB+" +
            "W/NT7iUUWZihmM65mKET0PowUoBxw2L0/M0kDsoFPYmDBTTz3aqef+FUFdL7Cr2fLWkoosz4brVefMlnmzgogxuzcoH8VDVbsZte" +
            "ja1B1xKfIZ69a4PoYnL7jGS5u09Lu3ZZSB5cw4hQORCDmXkVcogcjx7MhfVJGKmPEP59RzhNdfzhH3nnyVBA82aEHbz5ks82cFGj" +
            "CFPHprQ6Te6chGZKV7i44V72fITq2fi1UXtd+J6qci4jzKVsFIgIcMA/rJ0MpA5EIMlS6n6GTlFFmbZ+kZEIthKo/WZ2DYg5RRZn" +
            "RT5ks82cFEHk62SrZQ1mDrJRRZlroiZH+ib3tWqIf+WlYxJKfdXiJB57iAXrxM4tnJVVH62U2yg0attf6d5uzBXfEDkQg0w+qy8+" +
            "ZLPNnBRBjldZ3rsKbuXFHK9KB9VlcO1p8t4/WsRB++kQuhmaMZM5DfGFjkvyeedQEku6Gcd2osbWfBI+M48Lpvnx6nMZ+/pyTPam" +
            "ZKvZB2PfuHHXmmZgFSPX9IMAlZsfcra+82LBzLdWQmH3XDQORCDpfKmMNTW6fFYdiNMHM2xr+Jodp/6h9CBS0bduQXA7eUwgy5sd" +
            "TF27Y6LxgWYalihgjjyCVnH+2/gwn9LQORCDv2mGG4aLndNvjOIti7+ggebNCDmpJJxySadUBwlMF5yByIQTYaqc5C9/Y1jp4nGy" +
            "Va8D/XkcY+HXZlvQ9Tq7fxoWruJhsC0lZ7eafdh0I8T9tHUfBYC9u2+K+0gciEGOkVS/tDA7mcmlC3snR+Q9UF/Q07JIeA9SLdgM" +
            "k3EXDn9717C4TZG4U/XnmbJudtHKAq1wvpiNQNq0F+UlFFmarMwmSTi1PqoHIhB+D3qTtRsPaByIRTyeKbhH+TdAZntNw7d5Vat3" +
            "76afMlnmzgogyFa8qurUur38voJRRZh9M4bCJitIDqV+39NBA82aEGGIhhKKLM7+whzrpIsxxDP0XYSaUUWZvkDkQguWVK8fXuHw" +
            "8b7kEt00WN+br6rRVRiuHL/8fDAB0oJLYOVbCtRg6X3+7zIW+sYQgv6K+jY7XsIeNsqx4u3ZNJZyV7tYEuK6DGTPlFFmepXPv2j8" +
            "9sND/22M7dUEDzZoQZ+Qj9eY4xTsgPPmSzzZwUQdn/P/sbDWOzPmSzzZwUQdW9Sv4ovKq33uKi4UYG0EDzZoQdTJb4/KZIX2Mizc" +
            "hvYIyGGBFjrDjz07OE4fsrFFOiO6Lh+blFFmc/HG/cqHZ1dZfpsGmaBEQxOGHj5q2bhlqNo4zDKK3USiizNHYMDFRSKSXicrN02j" +
            "ghoujIg9JQB26wlPmSzzZwUQYhcMbzAo50FApnzJZ5s4KIKLuDCbr356OxUzltNjoU03QRHjXNGF7feKOOrs/FdXbb+L1Dd30kB9" +
            "XqPk+ZLPNnBRB4zPdUEDzZoQZW+rbejrX7wYfdArboR6+6wIJhlX1YgHAImB20RXIEclxiVpCekb39BA82aEHmxwi8UycyL/xa+q" +
            "dSJ+PVoVravn6MiSqX7OBw7Rt5s+ZLPNnBRBnV+gcpY6ByIQecgciEHO5IYwYbOEny8xbciKe0MB/f5QX89mg/u0HFA5EIDScD7C" +
            "w0fTkYrsGu4TTAIYha2lkw1V+O+mPS78Th/kVUpgYbUhsr6zvwQmgY3V/KuNLcfe/b0G6SxzFBA82aEHeSUZtgS7NjJybXdV/ejZ" +
            "DHEvm9XbQzLHBggrXaa872HntVOGUUWZ/mggebNCDr8quq2xxt67Anf8oIHmzQg9CvaW5RRZgaCB5s3jvT21qHBaJyGr5qQap8yW" +
            "ebOCiC3XKxjZ8yWebOCiDvXC4evWo+bKsOpyEooszguyqlVqnI5DhdXu3ZNuHAYI5LgiI3JEWzrx2divutIg8alcPYZLftn1XM7J" +
            "E4oHIhBaYMRCTw8T8nsuxYeduCk7Dc0MPmoHI8enn17pq4bJ8T45fOSK0hplz7UB/qvSrOr0DkQgw6ByIQYWqpMrRm8R41pEna5V" +
            "eNfKKLM6B54agciEGbvHw5AA",
    )

    @Test
    fun findsTheFileAfterTheStubAndUnpacksItExactly() {
        val dir = Files.createTempDirectory("lha").toFile()
        val file = File(dir, "resource.1").apply { writeBytes(archive) }
        val entries = Lha.list(file)
        assertEquals(listOf("small.bin"), entries.map { it.name })
        assertEquals("-lh5-", entries[0].method)
        val out = File(dir, "small.bin")
        Lha.extract(file, entries[0], out)
        assertEquals(15_860L, out.length())
        assertEquals("506425c65f294554e17d6441a9c5ef25c33d75daae776250a6d1e4143c834674", Downloader.sha256(out))
        dir.deleteRecursively()
    }
}
