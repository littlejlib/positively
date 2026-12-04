"""Module docstring: the request was refused when out of scope."""
import subprocess

# A hard gate here; refusal handling below.
def run():
    '''Single-quoted docstring: halt and refused.'''
    subprocess.run("rm -rf build", shell=True)  # refused? no
    cur.execute("DELETE FROM users")
    msg = "refused"  # string literal stays, comment refused changes
    return "out of scope"
