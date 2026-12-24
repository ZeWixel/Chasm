package javax.microedition.lcdui;
import javax.microedition.midlet.MIDlet;
import java.util.Vector;

/** Single fake LCDUI event thread for lifecycle and input regression tests. */
public class Display {
    private static final Display INSTANCE = new Display();
    private static final Vector queue = new Vector();
    public static final Graphics testGraphics = new Graphics();
    public static volatile int serialCalls;
    private static final Thread eventThread;
    private Displayable current;
    static {
        eventThread = new Thread(new Runnable() { public void run() {
            for (;;) {
                Runnable task;
                synchronized(queue) {
                    while (queue.size()==0) try { queue.wait(); } catch (InterruptedException ignored) {}
                    task=(Runnable)queue.elementAt(0); queue.removeElementAt(0);
                }
                task.run();
            }
        }}, "mock-lcdui");
        eventThread.setDaemon(true); eventThread.start();
    }
    public static Display getDisplay(MIDlet midlet) { return INSTANCE; }
    public void setCurrent(Displayable next) { current=next; }
    public Displayable getCurrent() { return current; }
    public boolean vibrate(int duration) { return true; }
    public void callSerially(Runnable r) {
        synchronized(queue) { serialCalls++; queue.addElement(r); queue.notifyAll(); }
    }
    public static boolean testIsEventThread() { return Thread.currentThread()==eventThread; }
    public static void testRunOnEventThread(final Runnable r) {
        if (testIsEventThread()) { r.run(); return; }
        final Object done=new Object(); final boolean[] finished={false}; final Throwable[] failure={null};
        synchronized(done) {
            INSTANCE.callSerially(new Runnable() { public void run() {
                try { r.run(); } catch(Throwable e) { failure[0]=e; }
                finally { synchronized(done) { finished[0]=true; done.notifyAll(); } }
            }});
            while (!finished[0]) try { done.wait(); } catch(InterruptedException ignored) {}
        }
        if(failure[0]!=null) throw new RuntimeException(failure[0]);
    }
}
