package android.os;
import java.io.*;
/** Opens a real host read-only descriptor; Android Binder/FD transport is not emulated. */
public final class ParcelFileDescriptor implements Closeable {
 public static final int MODE_READ_ONLY=0x10000000;
 public final File file;public final int mode;
 private final FileInputStream input;
 private ParcelFileDescriptor(File file,int mode) throws FileNotFoundException {this.file=file;this.mode=mode;input=new FileInputStream(file);}
 public static ParcelFileDescriptor open(File file,int mode) throws FileNotFoundException {
  if(mode!=MODE_READ_ONLY)throw new AssertionError("provider must open read-only");
  return new ParcelFileDescriptor(file,mode);
 }
 public FileDescriptor getFileDescriptor() throws IOException {return input.getFD();}
 @Override public void close() throws IOException {input.close();}
}
