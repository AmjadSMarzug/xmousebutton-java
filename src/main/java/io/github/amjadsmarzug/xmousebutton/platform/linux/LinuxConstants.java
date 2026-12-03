package io.github.amjadsmarzug.xmousebutton.platform.linux;

/** Constants from linux/input.h and linux/uinput.h, plus the ioctl encoding used to build requests. */
final class LinuxConstants {

    static final int O_RDONLY = 0;
    static final int O_WRONLY = 1;
    static final int O_NONBLOCK = 0x800;

    static final int EV_SYN = 0x00;
    static final int EV_KEY = 0x01;
    static final int EV_REL = 0x02;
    static final int EV_MSC = 0x04;

    static final int SYN_REPORT = 0;

    static final int REL_X = 0x00;
    static final int REL_Y = 0x01;
    static final int REL_HWHEEL = 0x06;
    static final int REL_WHEEL = 0x08;
    static final int REL_WHEEL_HI_RES = 0x0b;
    static final int REL_HWHEEL_HI_RES = 0x0c;

    static final int BTN_LEFT = 0x110;
    static final int BTN_RIGHT = 0x111;
    static final int BTN_MIDDLE = 0x112;
    static final int BTN_SIDE = 0x113;   // mouse button 4 (back)
    static final int BTN_EXTRA = 0x114;  // mouse button 5 (forward)
    static final int BTN_TASK = 0x117;

    static final int BUS_USB = 0x03;

    static final int INPUT_EVENT_SIZE = 24;
    static final int UINPUT_USER_DEV_SIZE = 1116;

    static final int EACCES = 13;
    static final int ENOENT = 2;

    private static final int IOC_WRITE = 1 << 30;

    private static long iow(char type, int nr, int size) {
        return IOC_WRITE | ((long) size << 16) | ((long) type << 8) | nr;
    }

    private static long io(char type, int nr) {
        return ((long) type << 8) | nr;
    }

    static final long UI_DEV_CREATE = io('U', 1);
    static final long UI_DEV_DESTROY = io('U', 2);
    static final long UI_SET_EVBIT = iow('U', 100, 4);
    static final long UI_SET_KEYBIT = iow('U', 101, 4);
    static final long UI_SET_RELBIT = iow('U', 102, 4);
    static final long EVIOCGRAB = iow('E', 0x90, 4);

    private LinuxConstants() {
    }
}
