The goal is to remove the instrumentation needed for tests
from the production class. I'd like to start with the test hooks.
I don't know what other options are available (annotations, aspect-oriented programming, etc.),
but I thought it might be possible to implement the instrumentation only in a
subclass in the test package.
For that to work, for example, the test hooks would have to be called only at the beginning or end of a method.
The subclass could then do something like this:

@Override
method(){
  testHook.notify();
  super.method();
}

What do you think?


