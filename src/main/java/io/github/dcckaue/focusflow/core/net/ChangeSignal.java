package io.github.dcckaue.focusflow.core.net;

/** Commit notification; waiters always re-read durable data after waking. */
public final class ChangeSignal {
    private long revision;
    public synchronized long revision(){return revision;}
    public synchronized void changed(){revision++;notifyAll();}
    public synchronized void await(long observed,long millis)throws java.io.IOException {
        long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(millis);
        while(revision==observed){long left=deadline-System.nanoTime();if(left<=0)return;
            try{java.util.concurrent.TimeUnit.NANOSECONDS.timedWait(this,left);}
            catch(InterruptedException ex){Thread.currentThread().interrupt();throw new java.io.IOException("Espera interrompida",ex);}
        }
    }
}
